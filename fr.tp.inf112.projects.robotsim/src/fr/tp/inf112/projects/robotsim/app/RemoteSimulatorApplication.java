package fr.tp.inf112.projects.robotsim.app;

import java.awt.Component;
import java.util.Arrays;
import java.util.logging.Logger;

import javax.swing.SwingUtilities;

import fr.tp.inf112.projects.canvas.view.CanvasViewer;
import fr.tp.inf112.projects.robotsim.model.RemoteFactoryPersistenceManager;
import fr.tp.inf112.projects.robotsim.model.RemoteFileCanvasChooser;

/**
 * Entry point for the <em>distributed</em> set-up: the viewer opens a factory
 * from the persistence server and drives its simulation on the remote
 * simulation microservice through a {@link RemoteSimulatorController}.
 * <p>
 * Run the persistence server and the simulation microservice first, then start
 * this viewer, open a factory (File &rarr; Open lists the models on the server)
 * and press Play - the simulation runs on the service and the viewer refreshes
 * from it. The service URL can be overridden as the first command-line argument.
 */
public class RemoteSimulatorApplication {

	private static final Logger LOGGER = Logger.getLogger(RemoteSimulatorApplication.class.getName());

	public static void main(final String[] args) {
		LOGGER.info("Starting the remote (distributed) robot simulator viewer...");
		LOGGER.config("With parameters " + Arrays.toString(args) + ".");

		final String serviceUrl = args.length > 0 ? args[0] : RemoteSimulatorController.DEFAULT_SERVICE_URL;

		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				final RemoteFileCanvasChooser canvasChooser = new RemoteFileCanvasChooser("factory", "Puck Factory");
				final RemoteFactoryPersistenceManager persistenceManager =
						new RemoteFactoryPersistenceManager(canvasChooser);
				final RemoteSimulatorController controller =
						new RemoteSimulatorController(null, persistenceManager, serviceUrl);
				final Component factoryViewer = new CanvasViewer(controller);
				canvasChooser.setViewer(factoryViewer);
			}
		});
	}
}
