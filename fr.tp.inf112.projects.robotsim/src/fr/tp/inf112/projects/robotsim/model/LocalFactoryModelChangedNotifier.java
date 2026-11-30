package fr.tp.inf112.projects.robotsim.model;

import java.util.ArrayList;
import java.util.List;

import fr.tp.inf112.projects.canvas.controller.Observer;

/**
 * In-process {@link FactoryModelChangedNotifier}: holds the observers directly
 * and calls them back. Used when the factory model is simulated in the same JVM
 * as the viewer (the monolithic set-up, and the viewer's own local notifier).
 * <p>
 * This holds the observer list that the {@link Factory} class used to own.
 */
public class LocalFactoryModelChangedNotifier implements FactoryModelChangedNotifier {

	private final List<Observer> observers;

	public LocalFactoryModelChangedNotifier() {
		observers = new ArrayList<>();
	}

	@Override
	public boolean addObserver(final Observer observer) {
		return observers.add(observer);
	}

	@Override
	public boolean removeObserver(final Observer observer) {
		return observers.remove(observer);
	}

	@Override
	public void notifyObservers() {
		for (final Observer observer : observers) {
			observer.modelChanged();
		}
	}
}
