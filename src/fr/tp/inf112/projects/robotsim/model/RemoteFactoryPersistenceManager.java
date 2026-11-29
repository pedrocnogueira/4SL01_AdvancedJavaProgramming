package fr.tp.inf112.projects.robotsim.model;

import fr.tp.inf112.projects.canvas.model.Canvas;
import fr.tp.inf112.projects.canvas.model.CanvasChooser;
import fr.tp.inf112.projects.canvas.model.impl.AbstractCanvasPersistenceManager;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class RemoteFactoryPersistenceManager extends AbstractCanvasPersistenceManager {

    private static final int PORT = 2800;


    public RemoteFactoryPersistenceManager(CanvasChooser canvasChooser) {
        super(canvasChooser);
    }

    @Override
    public Canvas read(String canvasId) throws IOException {
        try (Socket socket = new Socket("localhost", PORT)) {
            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();

            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());


            out.writeObject(canvasId);
            out.flush();

            return (Canvas) in.readObject();
        } catch (ClassNotFoundException e) {
            throw new IOException(e);
        }

    }

    @Override
    public void persist(Canvas canvasModel) throws IOException {
        try (Socket socket = new Socket("localhost", PORT)) {
            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();

            out.writeObject(canvasModel);
            out.flush();
        }

    }

    @Override
    public boolean delete(Canvas canvasModel) throws IOException {
        return false;
    }
}
