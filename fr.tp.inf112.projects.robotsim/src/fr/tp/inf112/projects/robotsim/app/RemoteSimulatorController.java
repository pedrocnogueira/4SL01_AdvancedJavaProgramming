package fr.tp.inf112.projects.robotsim.app;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.canvas.controller.Observer;
import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.canvas.model.CanvasPersistenceManager;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.RobotSimObjectMapper;

/**
 * A {@link SimulatorController} that runs its simulation on the remote
 * simulation microservice instead of in this JVM.
 * <p>
 * Starting the animation issues a {@code POST} that tells the service to read
 * the model from the persistence server and start simulating it; stopping it
 * issues a {@code DELETE}. While the animation runs, a background thread polls
 * the service ({@code GET}) for the latest state of the model and feeds each
 * fresh copy to the viewer through {@link #setCanvas(Canvas)}.
 * <p>
 * Each poll returns a brand-new {@link Factory} parsed from JSON, so the
 * observers (the viewer) cannot live on the model - they would be lost at the
 * next poll. This controller therefore keeps its own observer list and, on
 * every model swap, re-attaches those observers to the fresh model and notifies
 * them so the viewer repaints.
 */
public class RemoteSimulatorController extends SimulatorController {

	private static final Logger LOGGER = Logger.getLogger(RemoteSimulatorController.class.getName());

	/** Default base URL of the simulation microservice's REST API. */
	public static final String DEFAULT_SERVICE_URL = "http://localhost:8080/simulation";

	/** How often the viewer-update thread polls the service for a fresh model. */
	private static final long POLL_INTERVAL_MS = 200L;

	private final String serviceBaseUrl;

	private final HttpClient httpClient;

	/** Parses the JSON the service sends; same configuration the service serializes with. */
	private final ObjectMapper objectMapper;

	/**
	 * Observers kept at the controller level so they survive the model being
	 * replaced on every poll.
	 */
	private final List<Observer> observers;

	/** Id of the model currently being simulated remotely (the persistence file name). */
	private volatile String activeModelId;

	/** True while the animation is running and the viewer-update thread should keep polling. */
	private volatile boolean animationRunning;

	private Thread viewerUpdateThread;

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
		this.observers = new CopyOnWriteArrayList<>();
		this.animationRunning = false;
	}

	@Override
	public boolean addObserver(final Observer observer) {
		observers.add(observer);
		// Also register on the current model, if any, so local notifications reach it.
		super.addObserver(observer);

		return true;
	}

	@Override
	public boolean removeObserver(final Observer observer) {
		super.removeObserver(observer);

		return observers.remove(observer);
	}

	/**
	 * Tells the service to start simulating the current model, then starts polling
	 * it for fresh state.
	 */
	@Override
	public void startAnimation() {
		if (animationRunning) {
			// Already running - do not start a second polling thread.
			return;
		}

		final String modelId = currentModelId();
		if (modelId == null) {
			LOGGER.warning("No model selected - open a factory before starting the simulation.");

			return;
		}

		if (!requestStart(modelId)) {
			LOGGER.warning("The service refused to start simulating model '" + modelId + "'.");

			return;
		}

		activeModelId = modelId;
		animationRunning = true;
		startViewerUpdateThread();

		LOGGER.info("Started remote simulation of model '" + modelId + "'.");
	}

	/**
	 * Stops polling and tells the service to stop simulating the model.
	 */
	@Override
	public void stopAnimation() {
		animationRunning = false;
		stopViewerUpdateThread();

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
	 * Installs a fresh model and makes the viewer redraw it. Called both when the
	 * user opens a factory locally and on every poll of the running simulation.
	 */
	@Override
	public void setCanvas(final Canvas canvasModel) {
		super.setCanvas(canvasModel);

		// Re-attach the observers to the new model and notify them so the viewer
		// repaints the freshly received state.
		if (canvasModel instanceof Factory) {
			final Factory factoryModel = (Factory) canvasModel;
			for (final Observer observer : observers) {
				factoryModel.addObserver(observer);
			}
		}

		for (final Observer observer : observers) {
			observer.modelChanged();
		}
	}

	/** The id to simulate: the current canvas's id if one is open. */
	private String currentModelId() {
		final Canvas canvas = getCanvas();

		return canvas == null ? null : ((Factory) canvas).getId();
	}

	/** Loops while the animation runs, pulling the latest model from the service. */
	private void updateViewer() {
		while (animationRunning && !Thread.currentThread().isInterrupted()) {
			try {
				final Factory latestModel = fetchSimulatedModel(activeModelId);
				if (latestModel != null) {
					setCanvas(latestModel);
				}

				Thread.sleep(POLL_INTERVAL_MS);
			}
			catch (final InterruptedException ex) {
				Thread.currentThread().interrupt();

				break;
			}
			catch (final Exception ex) {
				// A transient failure (service momentarily unreachable) should not kill
				// the loop; log it and try again on the next tick.
				LOGGER.log(Level.WARNING, "Could not refresh model '" + activeModelId + "' from the service.", ex);
			}
		}
	}

	private void startViewerUpdateThread() {
		viewerUpdateThread = new Thread(this::updateViewer, "remote-simulation-viewer-update");
		viewerUpdateThread.setDaemon(true);
		viewerUpdateThread.start();
	}

	private void stopViewerUpdateThread() {
		if (viewerUpdateThread != null) {
			viewerUpdateThread.interrupt();
			viewerUpdateThread = null;
		}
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

	private Factory fetchSimulatedModel(final String modelId) throws Exception {
		final HttpRequest request = HttpRequest.newBuilder(modelUri(modelId))
				.GET()
				.build();
		final HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());

		if (response.statusCode() != 200 || response.body() == null || response.body().isBlank()) {
			return null;
		}

		return objectMapper.readValue(response.body(), Factory.class);
	}

	private URI modelUri(final String modelId) {
		// The REST path is /simulation/{id}; the id is a simple persistence file name.
		return URI.create(serviceBaseUrl + "/" + modelId);
	}
}
