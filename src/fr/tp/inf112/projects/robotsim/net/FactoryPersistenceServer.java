package fr.tp.inf112.projects.robotsim.net;

import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.robotsim.model.Factory;
import fr.tp.inf112.projects.robotsim.model.FactoryPersistenceManager;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FactoryPersistenceServer {

    private static final int PORT = 2800;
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
                    }
                } catch (IOException | ClassNotFoundException e) {
                    LOGGER.log(Level.WARNING, "Failed to handle a persistence request", e);                }
            }
        }

    }
}
