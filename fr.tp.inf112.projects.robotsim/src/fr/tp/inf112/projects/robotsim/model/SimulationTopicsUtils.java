package fr.tp.inf112.projects.robotsim.model;

/**
 * Shared Kafka naming and addressing for the event-driven simulation, used by
 * both sides so the producer (simulation microservice) and the consumer
 * (simulator viewer) always agree on the broker address and on the per-factory
 * topic name, derived from the factory id.
 *
 * This class is deliberately free of any Kafka-client dependency so it compiles
 * on the plain-Java simulator classpath; the Kafka {@code ConsumerConfig} and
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

	/**
	 * The topic for a factory id (the persistence file name). Kafka topic names may
	 * only contain ASCII letters, digits, '.', '_' and '-', so any other character
	 * of the id (e.g. a space) is replaced with '_'.
	 */
	public static String getTopicName(final String factoryModelId) {
		return TOPIC_PREFIX + factoryModelId.replaceAll("[^a-zA-Z0-9._-]", "_");
	}
}
