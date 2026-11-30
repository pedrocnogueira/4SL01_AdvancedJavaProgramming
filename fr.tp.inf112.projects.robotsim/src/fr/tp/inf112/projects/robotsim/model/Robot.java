package fr.tp.inf112.projects.robotsim.model;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;

import fr.tp.inf112.projects.canvas.model.Style;
import fr.tp.inf112.projects.canvas.model.impl.RGBColor;
import fr.tp.inf112.projects.robotsim.model.motion.Motion;
import fr.tp.inf112.projects.robotsim.model.path.FactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.path.JGraphTDijkstraFactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.shapes.CircularShape;
import fr.tp.inf112.projects.robotsim.model.shapes.PositionedShape;
import fr.tp.inf112.projects.robotsim.model.shapes.RectangularShape;

public class Robot extends Component {
	
	private static final long serialVersionUID = -1218857231970296747L;

	private static final Style STYLE = new ComponentStyle(RGBColor.GREEN, RGBColor.BLACK, 3.0f, null);

	private static final Style BLOCKED_STYLE = new ComponentStyle(RGBColor.RED, RGBColor.BLACK, 3.0f, new float[]{4.0f});

	private final Battery battery;
	
	private int speed;
	
	private List<Component> targetComponents;
	
	private transient Iterator<Component> targetComponentsIterator;
	
	private Component currTargetComponent;
	
	private transient Iterator<Position> currentPathPositionsIter;
	
	private transient boolean blocked;
	
	private Position blockedTargetPosition;
	
	/**
	 * Not serialized to JSON: it holds a navigation graph tied to the factory,
	 * which would create a reference cycle and is expensive to carry. It is rebuilt
	 * lazily from the (restored) factory when a deserialized robot starts moving -
	 * see {@link #getPathFinder()}.
	 */
	@JsonIgnore
	private FactoryPathFinder pathFinder;

	private Position nextPosition = null;

	protected Robot() {
		this(null, null, null, null, null);
	}

	public Robot(final Factory factory,
				 final FactoryPathFinder pathFinder,
				 final CircularShape shape,
				 final Battery battery,
				 final String name ) {
		super(factory, shape, name);
		
		this.pathFinder = pathFinder;
		
		this.battery = battery;
		
		targetComponents = new ArrayList<>();
		currTargetComponent = null;
		currentPathPositionsIter = null;
		speed = 5;
		blocked = false;
		blockedTargetPosition = null;
	}

	@Override
	public String toString() {
		return super.toString() + " battery=" + battery + "]";
	}

	protected int getSpeed() {
		return speed;
	}

	protected void setSpeed(final int speed) {
		this.speed = speed;
	}
	
	public Position getBlockedTargetPosition() {
		return blockedTargetPosition;
	}
	
	/**
	 * Public so Jackson serializes the robot's targets (and reads them back): a
	 * robot that has lost its targets would have nothing to move towards. The
	 * targets deserialize as independent copies, which is fine because navigation
	 * is driven by their positions, not their identity.
	 */
	public List<Component> getTargetComponents() {
		if (targetComponents == null) {
			targetComponents = new ArrayList<>();
		}

		return targetComponents;
	}
	
	public boolean addTargetComponent(final Component targetComponent) {
		return getTargetComponents().add(targetComponent);
	}
	
	public boolean removeTargetComponent(final Component targetComponent) {
		return getTargetComponents().remove(targetComponent);
	}
	
	@Override
	public boolean isMobile() {
		return true;
	}

	@Override
	public boolean behave() {
		if (getTargetComponents().isEmpty()) {
			return false;
		}
		
		if (currTargetComponent == null || hasReachedCurrentTarget()) {
			currTargetComponent = nextTargetComponentToVisit();
			
			computePathToCurrentTargetComponent();
		}

		return moveToNextPathPosition() != 0;
	}
		
	private Component nextTargetComponentToVisit() {
		if (targetComponentsIterator == null || !targetComponentsIterator.hasNext()) {
			targetComponentsIterator = getTargetComponents().iterator();
		}
		
		return targetComponentsIterator.hasNext() ? targetComponentsIterator.next() : null;
	}
	
	private int moveToNextPathPosition() {
		int displacement = 0;
		
		synchronized(getFactory()) {
			final Motion motion = computeMotion();
			if (motion != null) {
				final Position target = motion.getTargetPosition();
				final PositionedShape targetShape = new RectangularShape(target.getxCoordinate(), target.getyCoordinate(), 2, 2);
				
				while (getFactory().isSimulationStarted() && getFactory().hasMobileComponentAt(targetShape, this)) {
					blockedTargetPosition = target;
					
					if(isLivelyLocked()) {
						break;
					}
					
					try {
						getFactory().wait();
					} catch (final InterruptedException ex) {
						Thread.currentThread().interrupt();
						break;
					}
				}
					
				if (!getFactory().hasMobileComponentAt(targetShape, this)) {
					blockedTargetPosition = null;
	                displacement = motion.moveToTarget();
	                getFactory().notifyAll(); 
				}
			}
		}
		
		if (displacement != 0) {
			notifyObservers();
		} else if (nextPosition == null && isLivelyLocked()) {
			// Only sidestep from a regular move: if the sidestep itself is blocked,
			// give up for this cycle instead of recursing without bound.
			final Position freeNeighbouringPosition = findFreeNeighbouringPosition(); 
			
			if (freeNeighbouringPosition != null) {             
				nextPosition = freeNeighbouringPosition;             
				displacement = moveToNextPathPosition();
				nextPosition = null;
				computePathToCurrentTargetComponent();         
			} 
		}
		
		return displacement;
	}
	
	
	/**
	 * The path finder, rebuilt from the factory if it was not set (for instance on
	 * a model deserialized from JSON, where the path finder is not carried). Both
	 * concrete finders are equivalent for navigation, so a default JGraphT one is
	 * used when none was provided.
	 */
	private FactoryPathFinder getPathFinder() {
		if (pathFinder == null) {
			final Factory factory = getFactory();
			pathFinder = new JGraphTDijkstraFactoryPathFinder(factory, factory.getPathResolution());
		}

		return pathFinder;
	}

	private void computePathToCurrentTargetComponent() {
		final List<Position> currentPathPositions = getPathFinder().findPath(this, currTargetComponent);
		currentPathPositionsIter = currentPathPositions.iterator();
	}
	
	private Motion computeMotion() {
	    // A pending sidestep or a retried blocked position is a valid target even
	    // when the path itself has no positions left.
	    if (nextPosition == null && blockedTargetPosition == null && !currentPathPositionsIter.hasNext()) {
	        blocked = true;
	        return null;
	    }
	    final Position targetPosition = getTargetPosition();
	    return new Motion(getPosition(), targetPosition);
	}
	
	private Position getTargetPosition() {
		// If a target position was memorized, it means that the robot was blocked during the last iteration 
		// so it waited for another robot to pass. So try to move to this memorized position otherwise move to  
		// the next position from the path
		
		if (nextPosition != null) {
			return nextPosition;
		}
		
		return this.blockedTargetPosition == null ? currentPathPositionsIter.next() : this.blockedTargetPosition;
	}
	
	@JsonIgnore
	public boolean isLivelyLocked() {
	    if (blockedTargetPosition == null) {
	        return false;
	    }
			
	    final Component otherComponent = getFactory().getMobileComponentAt(blockedTargetPosition,     
	                                                                   this);

	    if (otherComponent instanceof Robot)  {
		    return getPosition().equals(((Robot) otherComponent).getBlockedTargetPosition());
	    }
	    
	    return false;
	}
	
	private Position findFreeNeighbouringPosition() {
		final int resolution = getFactory().getPathResolution();
				
		for(int dx = -1; dx < 2; dx++) {
			for(int dy = -1; dy < 2; dy++) {
				if (dx == 0 && dy == 0) {
					continue;
				}
				
				int currX = this.getxCoordinate() + dx * resolution;
				int currY = this.getyCoordinate() + dy * resolution;
				
				RectangularShape currentCandidate = new RectangularShape(currX, currY, resolution, resolution);
				boolean isBlocked = getFactory().hasMobileComponentAt(currentCandidate, this) || getFactory().hasObstacleAt(currentCandidate);
				
				if (!isBlocked) return new Position(currX, currY);

			}
		}
		
		return null;
	}

	private boolean hasReachedCurrentTarget() {
		return getPositionedShape().overlays(currTargetComponent.getPositionedShape());
	}
	
	@Override
	public boolean canBeOverlayed(final PositionedShape shape) {
		return true;
	}
	
	@Override
	public Style getStyle() {
		return blocked ? BLOCKED_STYLE : STYLE;
	}
}
