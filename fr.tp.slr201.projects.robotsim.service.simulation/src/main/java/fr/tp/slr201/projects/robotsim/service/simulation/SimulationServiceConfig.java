package fr.tp.slr201.projects.robotsim.service.simulation;

import java.util.HashMap;
import java.util.Map;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.RobotSimObjectMapper;
import fr.tp.inf112.projects.robotsim.model.SimulationTopicsUtils;

/**
 * Spring configuration for the simulation microservice.
 * <p>
 * Everything Kafka-producer-related is wired here in Java rather than in
 * {@code application.properties}, because the factory values must be serialized
 * with the model-aware {@link ObjectMapper} (the same one the serialization test
 * and the viewer use) so that what is published can be parsed back by the viewer.
 */
@Configuration
public class SimulationServiceConfig {

	/**
	 * The {@link ObjectMapper} used both by Spring Web (REST responses) and by the
	 * Kafka {@link JsonSerializer}. Single source of truth shared with the viewer.
	 */
	@Bean
	@Primary
	public ObjectMapper objectMapper() {
		return RobotSimObjectMapper.create();
	}

	/**
	 * Produces factory events keyed by a String, serializing the value with the
	 * model-aware object mapper.
	 */
	@Bean
	public ProducerFactory<String, Factory> producerFactory() {
		final Map<String, Object> config = new HashMap<>();
		config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, SimulationTopicsUtils.BOOTSTRAP_SERVERS);

		final JsonSerializer<Factory> factorySerializer = new JsonSerializer<>(objectMapper());

		return new DefaultKafkaProducerFactory<>(config, new StringSerializer(), factorySerializer);
	}

	/** The template the notifier uses to publish factory events to the topics. */
	@Bean
	@Primary
	public KafkaTemplate<String, Factory> kafkaTemplate() {
		return new KafkaTemplate<>(producerFactory());
	}
}
