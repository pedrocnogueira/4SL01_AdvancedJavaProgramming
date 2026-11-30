package fr.tp.inf112.projects.robotsim.app;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.canvas.controller.Observer;
import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.canvas.model.CanvasPersistenceManager;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.LocalFactoryModelChangedNotifier;
import fr.tp.inf112.projects.robotsim.model.RobotSimObjectMapper;

/**
 * A {@link SimulatorController} that runs its simulation on the remote
 * simulation microservice instead of in this JVM.
 *
 * Starting the animation issues a {@code POST} that tells the service to read
 * the model from the persistence server and start simulating it; stopping it
 * issues a {@code DELETE}. While the animation runs, the controller consumes the
 * model-change events the service publishes to the factory's Kafka topic (via a
 * {@link FactorySimulationEventConsumer}) and feeds each fresh model to the
 * viewer. This replaces the Exercise 3 approach of polling the service over REST.
 *
 * The viewer's observers are held by a {@link LocalFactoryModelChangedNotifier}
 * on the controller, not on the model (which is replaced by a brand-new parsed
 * {@link Factory} on every event), so the view is refreshed by notifying that
 * notifier each time a new model arrives.
 */
public class RemoteSimulatorController extends SimulatorController {

	private static final Logger LOGGER = Logger.getLogger(RemoteSimulatorController.class.getName());

	/** Default base URL of the simulation microservice's REST API. */
	public static final String DEFAULT_SERVICE_URL = "http://localhost:8080/simulation";

	private final String serviceBaseUrl;

	private final HttpClient httpClient;

	/** Parses the JSON carried by the Kafka events; same configuration the service serializes with. */
	private final ObjectMapper objectMapper;

	/**
	 * Holds the viewer observers at the controller level so they survive the model
	 * being replaced on every event; the view is refreshed by notifying it.
	 */
	private final LocalFactoryModelChangedNotifier localNotifier;

	/** Id of the model currently being simulated remotely (the persistence file name). */
	private volatile String activeModelId;

	/** True while the animation is running and the event consumer should keep reading. */
	private volatile boolean animationRunning;

	private Thread eventConsumerThread;

	public RemoteSimulatorController(final Factory factoryModel,
									 final CanvasPersistenceManager persistenceManager) {
		this(factoryModel, persistenceManager, DEFAULT_SERVICE_URL);
	}

	public RemoteSimulatorController(final Factory factoryModel,
									 final CanvasPersistenceManager persistenceManager,
									 final String serviceBaseUrl) {
		super(factoryModel, persistenceManager);

		this.serviceBaseUrl = serviceBaseUrl;
		this.httpClient = HttpClient.newHttpClient();
		this.objectMapper = RobotSimObjectMapper.create();
		this.localNotifier = new LocalFactoryModelChangedNotifier();
		this.animationRunning = false;
	}

	@Override
	public boolean addObserver(final Observer observer) {
		return localNotifier.addObserver(observer);
	}

	@Override
	public boolean removeObserver(final Observer observer) {
		return localNotifier.removeObserver(observer);
	}

	/**
	 * Tells the service to start simulating the current model, then starts
	 * consuming the model-change events it publishes.
	 */
	@Override
	public void startAnimation() {
		if (animationRunning) {
			// Already running: do not start a second consumer.
			return;
		}

		final String modelId = currentModelId();
		if (modelId == null) {
			LOGGER.warning("No model selected: open a factory before starting the simulation.");

			return;
		}

		if (!requestStart(modelId)) {
			LOGGER.warning("The service refused to start simulating model '" + modelId + "'.");

			return;
		}

		activeModelId = modelId;
		animationRunning = true;
		startEventConsumerThread();

		LOGGER.info("Started remote simulation of model '" + modelId + "'.");
	}

	/**
	 * Stops consuming events and tells the service to stop simulating the model.
	 */
	@Override
	public void stopAnimation() {
		animationRunning = false;
		stopEventConsumerThread();

		final String modelId = activeModelId;
		if (modelId != null) {
			requestStop(modelId);
			LOGGER.info("Stopped remote simulation of model '" + modelId + "'.");
		}
	}

	@Override
	public boolean isAnimationRunning() {
		return animationRunning;
	}

	/**
	 * Installs a fresh model and refreshes the viewer. Called when the user opens a
	 * factory locally and on every simulation event received from Kafka.
	 */
	@Override
	public void setCanvas(final Canvas canvasModel) {
		super.setCanvas(canvasModel);

		// The observers live on the controller's notifier, not on the (replaced)
		// model, so refresh the view by notifying them.
		localNotifier.notifyObservers();
	}

	/**
	 * Installs a fresh model from the JSON text of a simulation event. Parses it
	 * with the model-aware object mapper and refreshes the viewer. Called by the
	 * {@link FactorySimulationEventConsumer}.
	 */
	public void setCanvas(final String factoryModelAsJson) {
		try {
			final Factory factoryModel = objectMapper.readValue(factoryModelAsJson, Factory.class);
			setCanvas(factoryModel);
		}
		catch (final Exception ex) {
			LOGGER.log(Level.WARNING, "Could not parse a simulation event into a factory model.", ex);
		}
	}

	/** The id to simulate: the current canvas's id if one is open. */
	private String currentModelId() {
		final Canvas canvas = getCanvas();

		return canvas == null ? null : ((Factory) canvas).getId();
	}

	private void startEventConsumerThread() {
		eventConsumerThread = new Thread(() -> new FactorySimulationEventConsumer(this).consumeMessages(),
										 "remote-simulation-event-consumer");
		eventConsumerThread.setDaemon(true);
		eventConsumerThread.start();
	}

	private void stopEventConsumerThread() {
		// The consumer loop checks isAnimationRunning() after each short poll, so
		// clearing the flag (done in stopAnimation) lets it exit and close itself;
		// no interrupt, which would make KafkaConsumer.poll throw.
		eventConsumerThread = null;
	}

	// --- REST calls to the simulation microservice -------------------------------

	private boolean requestStart(final String modelId) {
		try {
			final HttpRequest request = HttpRequest.newBuilder(modelUri(modelId))
					.POST(HttpRequest.BodyPublishers.noBody())
					.build();
			final HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());

			return response.statusCode() == 200 && Boolean.parseBoolean(response.body().trim());
		}
		catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();

			return false;
		}
		catch (final Exception ex) {
			LOGGER.log(Level.WARNING, "Failed to start simulating model '" + modelId + "'.", ex);

			return false;
		}
	}

	private void requestStop(final String modelId) {
		try {
			final HttpRequest request = HttpRequest.newBuilder(modelUri(modelId))
					.DELETE()
					.build();
			httpClient.send(request, BodyHandlers.discarding());
		}
		catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		catch (final Exception ex) {
			LOGGER.log(Level.WARNING, "Failed to stop simulating model '" + modelId + "'.", ex);
		}
	}

	private URI modelUri(final String modelId) throws URISyntaxException {
		// The multi-argument URI constructor percent-encodes the path, so model ids
		// (file names) containing spaces or other reserved characters stay valid.
		final URI base = URI.create(serviceBaseUrl);

		return new URI(base.getScheme(), null, base.getHost(), base.getPort(), base.getPath() + "/" + modelId, null, null);
	}
}
