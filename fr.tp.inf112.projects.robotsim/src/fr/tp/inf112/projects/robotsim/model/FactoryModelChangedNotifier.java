package fr.tp.inf112.projects.robotsim.model;

import fr.tp.inf112.projects.canvas.controller.Observer;

/**
 * Notifies observers that a factory model has changed.
 * <p>
 * This responsibility used to live in the {@link Factory} class itself, which
 * broke the Single Responsibility Principle - the factory both carried the model
 * data and knew how to notify observers. Extracting it behind this interface lets
 * the factory delegate notification to a strategy chosen at run time: a local,
 * in-process notifier when the simulation runs in the same JVM as the viewer, or
 * a Kafka-based notifier that publishes model-change events to a broker when the
 * simulation runs remotely in the microservice.
 */
public interface FactoryModelChangedNotifier {

	/** Registers an observer to be notified on model changes. */
	boolean addObserver(Observer observer);

	/** Unregisters a previously-added observer. */
	boolean removeObserver(Observer observer);

	/** Notifies that the factory model has changed. */
	void notifyObservers();
}
