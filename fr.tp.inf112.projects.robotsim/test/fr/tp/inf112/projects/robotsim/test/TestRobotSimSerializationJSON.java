package fr.tp.inf112.projects.robotsim.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import fr.tp.inf112.projects.canvas.model.Figure;

import fr.tp.inf112.projects.canvas.model.impl.BasicPoint;
import fr.tp.inf112.projects.robotsim.model.Area;
import fr.tp.inf112.projects.robotsim.model.Battery;
import fr.tp.inf112.projects.robotsim.model.ChargingStation;
import fr.tp.inf112.projects.robotsim.model.Component;
import fr.tp.inf112.projects.robotsim.model.Conveyor;
import fr.tp.inf112.projects.robotsim.model.Door;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.Machine;
import fr.tp.inf112.projects.robotsim.model.Robot;
import fr.tp.inf112.projects.robotsim.model.RobotSimObjectMapper;
import fr.tp.inf112.projects.robotsim.model.Room;
import fr.tp.inf112.projects.robotsim.model.path.CustomDijkstraFactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.path.FactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.path.JGraphTDijkstraFactoryPathFinder;
import fr.tp.inf112.projects.robotsim.model.shapes.BasicPolygonShape;
import fr.tp.inf112.projects.robotsim.model.shapes.CircularShape;
import fr.tp.inf112.projects.robotsim.model.shapes.RectangularShape;

/**
 * Checks that the robotic factory model can be serialized to JSON text and read
 * back into an equivalent model that still simulates. Run it with the
 * {@code config/TestRobotSimSerializationJSON.launch} JUnit launch configuration.
 */
public class TestRobotSimSerializationJSON {

    private static final Logger LOGGER = Logger.getLogger(TestRobotSimSerializationJSON.class.getName());

    /**
     * The {@link ObjectMapper} configured for the factory model. Delegates to
     * {@link RobotSimObjectMapper#create()}, the single source of truth shared with
     * the remote controller and mirrored by the simulation microservice.
     */
    public static ObjectMapper objectMapper() {
        return RobotSimObjectMapper.create();
    }

    /**
     * Serializes the given factory to JSON and reads it back, returning the parsed
     * copy. Reused by the simulator tests to run on a round-tripped model.
     */
    public static Factory roundTrip(final Factory factory) throws Exception {
        final ObjectMapper objectMapper = objectMapper();
        final String json = objectMapper.writeValueAsString(factory);

        return objectMapper.readValue(json, Factory.class);
    }

    /**
     * Returns a sample factory that has been serialized to JSON text and read back
     * into a model. Used by the second testing stage to launch the simulator on a
     * round-tripped model and confirm it still simulates correctly.
     */
    public static Factory buildRoundTrippedFactory() throws Exception {
        return roundTrip(buildFactory());
    }

    @Test
    public void roundTripKeepsTheModel() throws Exception {
        final Factory factory = buildFactory();

        final Factory roundTrip = roundTrip(factory);
        LOGGER.info(roundTrip.toString());

        assertEquals(factory.getName(), roundTrip.getName());
        assertEquals(componentSummaries(factory), componentSummaries(roundTrip));
    }

    /**
     * Second testing stage: the round-tripped model must still simulate, i.e. its
     * robots move and no simulation thread dies (e.g. on a livelock).
     */
    @Test
    public void roundTrippedFactorySimulates() throws Exception {
        final Factory factory = buildRoundTrippedFactory();
        final List<Throwable> threadFailures = Collections.synchronizedList(new ArrayList<>());
        final Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, ex) -> threadFailures.add(ex));

        try {
            final List<String> before = robotPositions(factory);
            factory.startSimulation();
            Thread.sleep(5000);
            factory.stopSimulation();

            assertNotEquals(before, robotPositions(factory), "The robots did not move.");
            assertTrue(threadFailures.isEmpty(), "A simulation thread failed: " + threadFailures);
        }
        finally {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        }
    }

    private static List<String> componentSummaries(final Factory factory) {
        final List<String> summaries = new ArrayList<>();
        for (final Figure figure : factory.getFigures()) {
            final Component component = (Component) figure;
            summaries.add(component.getClass().getSimpleName() + " '" + component.getName() + "' at ("
                    + component.getxCoordinate() + ", " + component.getyCoordinate() + ")");
        }

        return summaries;
    }

    private static List<String> robotPositions(final Factory factory) {
        final List<String> positions = new ArrayList<>();
        synchronized (factory) {
            for (final Figure figure : factory.getFigures()) {
                if (figure instanceof Robot) {
                    final Robot robot = (Robot) figure;
                    positions.add(robot.getxCoordinate() + "," + robot.getyCoordinate());
                }
            }
        }

        return positions;
    }

    public static Factory buildFactory() {
        final Factory factory = new Factory(200, 200, "Simple Test Puck Factory", 5);
        final Room room1 = new Room(factory, new RectangularShape(20, 20, 75, 75), "Production Room 1");
        new Door(room1, Room.WALL.BOTTOM, 10, 20, true, "Entrance");
        final Area area1 = new Area(room1, new RectangularShape(35, 35, 50, 50), "Production Area 1");
        final Machine machine1 = new Machine(area1, new RectangularShape(50, 50, 15, 15), "Machine 1");

        final Room room2 = new Room(factory, new RectangularShape(120, 22, 75, 75), "Production Room 2");
        new Door(room2, Room.WALL.LEFT, 10, 20, true, "Entrance");
        final Area area2 = new Area(room2, new RectangularShape(135, 35, 50, 50), "Production Area 2");
        final Machine machine2 = new Machine(area2, new RectangularShape(150, 50, 15, 15), "Machine 2");

        final int baselineSize = 3;
        final int xCoordinate = 10;
        final int yCoordinate = 165;
        final int width = 10;
        final int height = 30;
        final BasicPolygonShape conveyorShape = new BasicPolygonShape();
        conveyorShape.addPoint(new BasicPoint(xCoordinate, yCoordinate));
        conveyorShape.addPoint(new BasicPoint(xCoordinate + width, yCoordinate));
        conveyorShape.addPoint(new BasicPoint(xCoordinate + width, yCoordinate + height - baselineSize));
        conveyorShape.addPoint(new BasicPoint(xCoordinate + width + baselineSize, yCoordinate + height - baselineSize));
        conveyorShape.addPoint(new BasicPoint(xCoordinate + width + baselineSize, yCoordinate + height));
        conveyorShape.addPoint(new BasicPoint(xCoordinate - baselineSize, yCoordinate + height));
        conveyorShape.addPoint(new BasicPoint(xCoordinate - baselineSize, yCoordinate + height - baselineSize));
        conveyorShape.addPoint(new BasicPoint(xCoordinate, yCoordinate + height - baselineSize));
        final Conveyor conveyor1 = new Conveyor(factory, conveyorShape, "Conveyor 1");

        final Room chargingRoom = new Room(factory, new RectangularShape(125, 125, 50, 50), "Charging Room");
        new Door(chargingRoom, Room.WALL.RIGHT, 10, 20, false, "Entrance");
        final ChargingStation chargingStation = new ChargingStation(factory, new RectangularShape(150, 145, 15, 15), "Charging Station");

        final int resolution = factory.getPathResolution();
        final FactoryPathFinder jgraphPathFinder = new JGraphTDijkstraFactoryPathFinder(factory, resolution);
        final Robot robot1 = new Robot(factory, jgraphPathFinder, new CircularShape(5, 5, 2), new Battery(10), "Robot 1");
        robot1.addTargetComponent(machine1);
        robot1.addTargetComponent(machine2);
        robot1.addTargetComponent(conveyor1);
        robot1.addTargetComponent(chargingStation);

        final FactoryPathFinder customPathFinder = new CustomDijkstraFactoryPathFinder(factory, resolution);
        final Robot robot2 = new Robot(factory, customPathFinder, new CircularShape(45, 5, 2), new Battery(10), "Robot 2");
        robot2.addTargetComponent(machine1);
        robot2.addTargetComponent(machine2);
        robot2.addTargetComponent(conveyor1);
        robot2.addTargetComponent(chargingStation);

        return factory;
    }
}
