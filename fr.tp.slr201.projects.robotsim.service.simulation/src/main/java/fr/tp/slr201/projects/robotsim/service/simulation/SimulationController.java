package fr.tp.slr201.projects.robotsim.service.simulation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.FactoryModelChangedNotifier;
import fr.tp.inf112.projects.robotsim.model.RemoteFactoryPersistenceManager;

/**
 * REST endpoints to start, observe and stop robotic factory simulations. Each
 * model being simulated is kept in memory, keyed by its id.
 */
@RestController
@RequestMapping("/simulation")
public class SimulationController {

    private static final Logger LOGGER = Logger.getLogger(SimulationController.class.getName());

    /** Models currently being simulated, keyed by their id (the file name on the persistence server). */
    private final Map<String, Factory> simulatedModels = new ConcurrentHashMap<>();

    /** Reads models from the Exercise 2 persistence server over a socket. */
    private final RemoteFactoryPersistenceManager persistenceManager = new RemoteFactoryPersistenceManager(null);

    /** Publishes factory events to the per-factory Kafka topics (see {@link SimulationServiceConfig}). */
    @Autowired
    private KafkaTemplate<String, Factory> simulationEventTemplate;

    /**
     * Starts simulating the model with the given id: reads it from the persistence
     * server, stores it, and starts its simulation. If the model is already being
     * simulated, the running simulation is kept (a second viewer simply joins it).
     *
     * @return {@code true} if the model is being simulated, {@code false} otherwise.
     */
    @PostMapping("/{id}")
    public synchronized boolean startSimulation(@PathVariable final String id) {
        LOGGER.info("Request to start simulating model '" + id + "'.");

        final Factory runningModel = simulatedModels.get(id);
        if (runningModel != null && runningModel.isSimulationStarted()) {
            LOGGER.info("Model '" + id + "' is already being simulated.");

            return true;
        }

        try {
            final Factory factoryModel = (Factory) persistenceManager.read(id);
            simulatedModels.put(id, factoryModel);

            // Publish this model's changes as Kafka events instead of notifying
            // local observers (there are none on the service side).
            final FactoryModelChangedNotifier notifier =
                    new KafkaFactoryModelChangeNotifier(factoryModel, simulationEventTemplate);
            factoryModel.setNotifier(notifier);

            factoryModel.startSimulation();

            return true;
        }
        catch (final Exception ex) {
            LOGGER.log(Level.WARNING, "Could not start simulating model '" + id + "'.", ex);

            return false;
        }
    }

    /**
     * Returns the current state of a simulated model so a remote viewer can display
     * it, or 404 if no model with this id is being simulated.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Factory> getSimulatedModel(@PathVariable final String id) {
        final Factory factoryModel = simulatedModels.get(id);

        return factoryModel == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(factoryModel);
    }

    /**
     * Stops the simulation of the model with the given id and forgets it.
     */
    @DeleteMapping("/{id}")
    public synchronized void stopSimulation(@PathVariable final String id) {
        LOGGER.info("Request to stop simulating model '" + id + "'.");

        final Factory factoryModel = simulatedModels.remove(id);
        if (factoryModel != null) {
            factoryModel.stopSimulation();
        }
    }
}
