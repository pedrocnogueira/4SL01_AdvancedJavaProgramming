package fr.tp.inf112.projects.robotsim.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.databind.jsontype.PolymorphicTypeValidator;

import fr.tp.inf112.projects.canvas.model.impl.BasicPoint;
import fr.tp.inf112.projects.robotsim.model.shapes.PositionedShape;

/**
 * Builds the {@link ObjectMapper} used to serialize and deserialize factory
 * models to and from JSON.
 * <p>
 * A factory holds polymorphic collections (components, shapes, points), so the
 * mapper activates default typing - each value carries its concrete type id -
 * restricted to the model packages by a {@link PolymorphicTypeValidator} so no
 * arbitrary class can be instantiated from incoming JSON.
 * <p>
 * This is the single source of truth for that configuration: the serialization
 * test and the remote controller both use it, and the simulation microservice's
 * {@code ObjectMapper} bean mirrors it, so what one side writes the other can
 * always read back.
 */
public final class RobotSimObjectMapper {

	private RobotSimObjectMapper() {
		// Utility class: no instances.
	}

	public static ObjectMapper create() {
		final PolymorphicTypeValidator typeValidator = BasicPolymorphicTypeValidator.builder()
				.allowIfSubType(PositionedShape.class.getPackageName())
				.allowIfSubType(Component.class.getPackageName())
				.allowIfSubType(BasicPoint.class.getPackageName())
				.allowIfSubType(ArrayList.class.getName())
				.allowIfSubType(LinkedHashSet.class.getName())
				.build();

		final ObjectMapper objectMapper = new ObjectMapper();
		objectMapper.activateDefaultTyping(typeValidator, ObjectMapper.DefaultTyping.NON_FINAL);

		return objectMapper;
	}
}
