package fr.tp.inf112.projects.robotsim.app;

import java.time.Duration;
import java.util.Collections;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Logger;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.SimulationTopicsUtils;

/**
 * Consumes the simulation events the microservice publishes to a factory's Kafka
 * topic and feeds each one to the {@link RemoteSimulatorController}. The event
 * value is the JSON text of the simulated factory; the controller parses it with
 * its model-aware object mapper and refreshes the viewer.
 * <p>
 * Each viewer uses a unique consumer group so it receives every event (rather
 * than sharing/splitting the stream with other viewers), and reads from the
 * latest offset so it tracks the live simulation instead of replaying history
 * left on the topic by previous runs.
 */
public class FactorySimulationEventConsumer {

	private static final Logger LOGGER = Logger.getLogger(FactorySimulationEventConsumer.class.getName());

	private static final String GROUP_ID_PREFIX = "Factory-Simulation-Group-";

	private final KafkaConsumer<String, String> consumer;

	private final RemoteSimulatorController controller;

	public FactorySimulationEventConsumer(final RemoteSimulatorController controller) {
		this.controller = controller;

		final Properties props = new Properties();
		props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, SimulationTopicsUtils.BOOTSTRAP_SERVERS);
		props.put(ConsumerConfig.GROUP_ID_CONFIG, GROUP_ID_PREFIX + UUID.randomUUID());
		props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
		props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

		this.consumer = new KafkaConsumer<>(props);

		final String topicName = SimulationTopicsUtils.getTopicName((Factory) controller.getCanvas());
		this.consumer.subscribe(Collections.singletonList(topicName));

		LOGGER.info("Subscribed to simulation topic '" + topicName + "'.");
	}

	/**
	 * Reads events until the controller's animation stops, feeding each event's
	 * JSON to the controller. The Kafka consumer polls the broker on our behalf.
	 */
	public void consumeMessages() {
		try {
			while (controller.isAnimationRunning()) {
				final ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(100));

				for (final ConsumerRecord<String, String> record : records) {
					LOGGER.fine("Received a simulation event of " + record.value().length() + " JSON chars.");
					controller.setCanvas(record.value());
				}
			}
		}
		finally {
			consumer.close();
		}
	}
}
