package fr.tp.inf112.projects.robotsim.model;

import java.util.ArrayList;
import java.util.List;

import fr.tp.inf112.projects.robotsim.model.shapes.PositionedShape;
import fr.tp.inf112.projects.robotsim.model.shapes.RectangularShape;

public class Room extends Component {
	
	private static final long serialVersionUID = 1449569724908316962L;

	public static enum WALL {LEFT, TOP, RIGHT, BOTTOM};
	
	private static final int WALL_THICKNESS = 5;

	private final List<Area> areas;

	private final List<Door> doors;

	protected Room() {
		this(null, null, null);
	}

	public Room(final Factory factory,
				final RectangularShape shape,
				final String name) {
		super(factory, shape, name);

		areas = new ArrayList<>();
		doors = new ArrayList<>();
	}

	// The four walls are derived from the room's shape, so they are computed on
	// demand rather than stored. Storing them broke JSON deserialization: Jackson
	// builds the object with the empty constructor (null shape) and sets the real
	// shape afterwards, so walls captured at construction time would be wrong and
	// never recomputed - letting robots path straight through them.

	private PositionedShape getLeftWall() {
		return new RectangularShape(getxCoordinate(), getyCoordinate(), WALL_THICKNESS, getHeight() + WALL_THICKNESS);
	}

	private PositionedShape getRightWall() {
		return new RectangularShape(getxCoordinate() + getWidth(), getyCoordinate(), WALL_THICKNESS, getHeight() + WALL_THICKNESS);
	}

	private PositionedShape getTopWall() {
		return new RectangularShape(getxCoordinate(), getyCoordinate(), getWidth(), WALL_THICKNESS);
	}

	private PositionedShape getBottomWall() {
		return new RectangularShape(getxCoordinate(), getyCoordinate() + getHeight(), getWidth(), WALL_THICKNESS);
	}
	
	protected boolean addArea(final Area area) {
		return areas.add(area);
	}
	
	protected boolean addDoor(final Door door) {
		return doors.add(door);
	}
	
	public List<Area> getAreas() {
		return areas;
	}

	public List<Door> getDoors() {
		return doors;
	}

	@Override
	public boolean overlays(final PositionedShape shape) {
		return getLeftWall().overlays(shape) || getRightWall().overlays(shape) ||
			   getTopWall().overlays(shape) || getBottomWall().overlays(shape);
	}

	@Override
	public boolean canBeOverlayed(final PositionedShape shape) {
		final Door overlayedDoor = getOverlayedDoor(shape);

		if (overlayedDoor != null) {
			return overlayedDoor.canBeOverlayed(shape);
		}

		if (getLeftWall().overlays(shape) || getRightWall().overlays(shape) ||
			getTopWall().overlays(shape) || getBottomWall().overlays(shape)) {
			return false;
		}

		return true;
	}
	
	private Door getOverlayedDoor(final PositionedShape shape) {
		for (final Door door : getDoors()) {
			if (door.overlays(shape)) {
				return door;
			}
		}
		
		return null;
	}

	@Override
	public String toString() {
		return super.toString() + " areas=" + areas + "]";
	}
}
