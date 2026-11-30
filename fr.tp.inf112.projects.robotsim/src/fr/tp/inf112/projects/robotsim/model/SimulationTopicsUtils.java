package fr.tp.inf112.projects.robotsim.model;

/**
 * Shared Kafka naming/addressing for the event-driven simulation, used by both
 * sides so the producer (simulation microservice) and the consumer (simulator
 * viewer) always agree:
 * <ul>
 *   <li>the broker address, and</li>
 *   <li>the per-factory topic name, derived from the factory id.</li>
 * </ul>
 * This class is deliberately free of any Kafka-client dependency so it compiles
 * on the plain-Java simulator classpath; the Kafka {@code ConsumerConfig} /
 * {@code ProducerConfig} keys live with the consumer and the producer config.
 */
public final class SimulationTopicsUtils {

	/** Address of the Kafka broker. */
	public static final String BOOTSTRAP_SERVERS = "localhost:9092";

	/** Prefix for the per-factory simulation topics. */
	private static final String TOPIC_PREFIX = "simulation-";

	private SimulationTopicsUtils() {
		// Utility class: no instances.
	}

	/** The topic a given factory's simulation events are published to. */
	public static String getTopicName(final Factory factoryModel) {
		return getTopicName(factoryModel.getId());
	}

	/** The topic for a factory id (the persistence file name). */
	public static String getTopicName(final String factoryModelId) {
		return TOPIC_PREFIX + factoryModelId;
	}
}
