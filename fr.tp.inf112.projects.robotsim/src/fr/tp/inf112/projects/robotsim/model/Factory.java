package fr.tp.inf112.projects.robotsim.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonManagedReference;

import fr.tp.inf112.projects.canvas.controller.Observable;
import fr.tp.inf112.projects.canvas.controller.Observer;
import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.canvas.model.Figure;
import fr.tp.inf112.projects.canvas.model.Style;
import fr.tp.inf112.projects.robotsim.model.shapes.PositionedShape;
import fr.tp.inf112.projects.robotsim.model.shapes.RectangularShape;

public class Factory extends Component implements Canvas, Observable {

	private static final long serialVersionUID = 5156526483612458192L;
	
	private static final ComponentStyle DEFAULT = new ComponentStyle(5.0f);

    @JsonManagedReference
    private List<Component> components;

	private transient List<Observer> observers;

	private transient volatile boolean simulationStarted;

	/** Component threads of the current (or last) simulation run. */
	private transient List<Thread> simulationThreads;

	private int pathResolution;

	public Factory(final int width,
				   final int height,
				   final String name,
				   final int pathResolution) {
		super(null, new RectangularShape(0, 0, width, height), name);
		
		this.pathResolution = pathResolution;
		components = new ArrayList<>();
		observers = null;
		simulationStarted = false;
	}

	/**
	 * Empty constructor required by Jackson: it instantiates the object with this
	 * constructor and then fills the fields from the parsed JSON.
	 */
	protected Factory() {
		this(0, 0, null, 0);
	}

	protected List<Observer> getObservers() {
		if (observers == null) {
			observers = new ArrayList<>();
		}
		
		return observers;
	}

	@Override
	public boolean addObserver(Observer observer) {
		return getObservers().add(observer);
	}

	@Override
	public boolean removeObserver(Observer observer) {
		return getObservers().remove(observer);
	}
	
	protected void notifyObservers() {
		for (final Observer observer : getObservers()) {
			observer.modelChanged();
		}
	}
	
	public boolean addComponent(final Component component) {
		if (components.add(component)) {
			notifyObservers();
			
			return true;
		}
		
		return false;
	}

	public boolean removeComponent(final Component component) {
		if (components.remove(component)) {
			notifyObservers();
			
			return true;
		}
		
		return false;
	}

	protected List<Component> getComponents() {
		return components;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	@Override
	@JsonIgnore
	public Collection<Figure> getFigures() {
		return (Collection) components;
	}
	
	public int getPathResolution() {
		return pathResolution;
	}

	public void setPathResolution(int pathResolution) {
		this.pathResolution = pathResolution;
	}

	@Override
	public String toString() {
		return super.toString() + " components=" + components + "]";
	}
	
	public boolean isSimulationStarted() {
		return simulationStarted;
	}

	public void startSimulation() {
		if (!isSimulationStarted()) {
			// Threads of a previous run may still be finishing their last cycle; starting
			// before they exit would give those components a second thread.
			awaitSimulationThreads();
			this.simulationStarted = true;
			notifyObservers();

			behave();
		}
	}

	public void stopSimulation() {
		if (isSimulationStarted()) {
			synchronized (this) {
				this.simulationStarted = false;
				// Wake robots waiting for a position so their threads see the stop and exit.
				notifyAll();
			}

			notifyObservers();
		}
	}

	private void awaitSimulationThreads() {
		if (simulationThreads == null) {
			return;
		}

		for (final Thread thread : simulationThreads) {
			try {
				thread.join(1000);
			} catch (final InterruptedException ex) {
				Thread.currentThread().interrupt();
				return;
			}
		}

		simulationThreads = null;
	}

	@Override
	public boolean behave() {
		simulationThreads = new ArrayList<>();

		for (final Component component : getComponents()) {
			final Thread thread = new Thread(component, "robotsim-" + component.getName());
			simulationThreads.add(thread);
			thread.start();
		}

		return true;
	}
	
	@Override
	public Style getStyle() {
		return DEFAULT;
	}
	
	public boolean hasObstacleAt(final PositionedShape shape) {
		for (final Component component : getComponents()) {
			if (component.overlays(shape) && !component.canBeOverlayed(shape)) {
				return true;
			}
		}
		
		return false;
	}
	
	public boolean hasMobileComponentAt(final PositionedShape shape,
										final Component movingComponent) {
		for (final Component component : getComponents()) {
			if (component != movingComponent && component.isMobile() && component.overlays(shape)) {
				return true;
			}
		}
		
		return false;
	}
	
	public Component getMobileComponentAt(	final Position position,
											final Component ignoredComponent) {
		if (position == null) {
			return null;
		}
		
		return getMobileComponentAt(new RectangularShape(position.getxCoordinate(), position.getyCoordinate(), 2, 2), ignoredComponent);
	}
	
	public Component getMobileComponentAt(	final PositionedShape shape,
											final Component ignoredComponent) {
		if (shape == null) {
			return null;
		}
		
		for (final Component component : getComponents()) {
			if (component != ignoredComponent && component.isMobile() && component.overlays(shape)) {
				return component;
			}
		}
		
		return null;
	}
}
