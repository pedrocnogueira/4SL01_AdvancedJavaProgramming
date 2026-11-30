package fr.tp.slr201.projects.robotsim.service.simulation;

import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.SendResult;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import fr.tp.inf112.projects.canvas.controller.Observer;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.FactoryModelChangedNotifier;
import fr.tp.inf112.projects.robotsim.model.SimulationTopicsUtils;

/**
 * A {@link FactoryModelChangedNotifier} that publishes each model change as an
 * event to the factory's Kafka topic instead of calling local observers. The
 * simulation microservice installs this on the factory it simulates, so remote
 * viewers subscribed to the topic are notified of every change.
 *
 * The topic ({@code simulation-<factory id>}) is created when the notifier is
 * constructed (see {@link #createTopic()}); the name comes from {@link SimulationTopicsUtils}
 * so the viewer subscribes to exactly the topic this notifier publishes to.
 */
public class KafkaFactoryModelChangeNotifier implements FactoryModelChangedNotifier {

	private static final Logger LOGGER = Logger.getLogger(KafkaFactoryModelChangeNotifier.class.getName());

	private final Factory factoryModel;

	private final KafkaTemplate<String, Factory> simulationEventTemplate;

	private final String topicName;

	public KafkaFactoryModelChangeNotifier(final Factory factoryModel,
										   final KafkaTemplate<String, Factory> simulationEventTemplate) {
		this.factoryModel = factoryModel;
		this.simulationEventTemplate = simulationEventTemplate;
		this.topicName = SimulationTopicsUtils.getTopicName(factoryModel);

		createTopic();
	}

	/**
	 * Creates the topic up front, with an admin client using the template's own
	 * connection settings. If that fails (e.g. the broker is not reachable yet),
	 * the broker's topic auto-creation still creates it on first publish.
	 */
	private void createTopic() {
		final NewTopic topic = TopicBuilder.name(topicName).build();

		final KafkaAdmin admin = new KafkaAdmin(new HashMap<>(
				simulationEventTemplate.getProducerFactory().getConfigurationProperties()));
		admin.setOperationTimeout(5);

		try {
			admin.createOrModifyTopics(topic);
		}
		catch (final Exception ex) {
			LOGGER.log(Level.WARNING, "Could not create topic '" + topicName + "'; relying on broker auto-creation.", ex);
		}
	}

	/**
	 * Observers are remote (Kafka subscribers), not held locally, so there is
	 * nothing to add or remove here.
	 */
	@Override
	public boolean addObserver(final Observer observer) {
		return false;
	}

	@Override
	public boolean removeObserver(final Observer observer) {
		return false;
	}

	/** Publishes the current factory state to its Kafka topic. */
	@Override
	public void notifyObservers() {
		final Message<Factory> factoryMessage = MessageBuilder.withPayload(factoryModel)
				.setHeader(KafkaHeaders.TOPIC, topicName)
				.build();

		final CompletableFuture<SendResult<String, Factory>> sendResult =
				simulationEventTemplate.send(factoryMessage);

		sendResult.whenComplete((result, ex) -> {
			if (ex != null) {
				LOGGER.log(Level.WARNING, "Failed to publish a simulation event to topic '" + topicName + "'.", ex);
			}
		});
	}
}
