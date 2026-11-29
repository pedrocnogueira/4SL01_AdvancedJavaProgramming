package fr.tp.inf112.projects.robotsim.net;

import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.FactoryPersistenceManager;

import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FactoryPersistenceServer {

    private static final int PORT = 2800;
    private static final String MODEL_FILE_EXTENSION = ".factory";
    private static final Logger LOGGER = Logger.getLogger(FactoryPersistenceServer.class.getName());

    public static void main(String[] args) throws IOException  {

        FactoryPersistenceManager persistenceManager = new FactoryPersistenceManager(null);

        try (
            ServerSocket serverSocket = new ServerSocket(PORT)
        ) {
            while (true) {
                try (Socket socket = serverSocket.accept()) {

                    ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                    out.flush();

                    ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

                    Object request = in.readObject();

                    if (request instanceof String) {
                        Canvas model = persistenceManager.read((String) request);
                        out.writeObject(model);
                        out.flush();
                    } else if (request instanceof Factory) {
                        persistenceManager.persist((Factory) request);
                    } else if (request instanceof PersistenceCommand) {
                        // LIST: reply with the names of the model files that sit
                        // directly in the server's working directory.
                        String[] models = new File(".").list((dir, name) -> name.endsWith(MODEL_FILE_EXTENSION));
                        if (models == null) {
                            models = new String[0];
                        }
                        out.writeObject(models);
                        out.flush();
                    }
                } catch (IOException | ClassNotFoundException e) {
                    LOGGER.log(Level.WARNING, "Failed to handle a persistence request", e);                }
            }
        }

    }
}
