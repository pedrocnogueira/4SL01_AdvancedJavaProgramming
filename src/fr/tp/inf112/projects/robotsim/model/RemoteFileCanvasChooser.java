package fr.tp.inf112.projects.robotsim.model;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import javax.swing.JOptionPane;

import fr.tp.inf112.projects.canvas.view.FileCanvasChooser;
import fr.tp.inf112.projects.robotsim.net.PersistenceCommand;

/**
 * A {@link FileCanvasChooser} whose model files live on a remote persistence
 * server rather than the local file system. Instead of a local {@code JFileChooser},
 * the "open" case lists the models available on the server and the "save" case
 * simply asks the user for a file name.
 */
public class RemoteFileCanvasChooser extends FileCanvasChooser {

    /** Must match the port the persistence server listens on. */
    private static final int PORT = 2800;

    public RemoteFileCanvasChooser(final String fileExtension,
                                   final String documentTypeLabel) {
        super(fileExtension, documentTypeLabel);
    }

    /**
     * {@inheritDoc}
     *
     * When {@code open} is {@code true}, the model files available on the server
     * are shown in a drop-down so the user can pick one. When it is {@code false},
     * the user is prompted to type a file name for the model to be saved.
     */
    @Override
    protected String browseCanvases(final boolean open)
    throws IOException {
        if (open) {
            final String[] models = listServerModels();

            if (models.length == 0) {
                JOptionPane.showMessageDialog(getViewer(), "There is no model to open on the server.");

                return null;
            }

            final Object selectedModel = JOptionPane.showInputDialog(getViewer(),
                                                                     "Choose a model to open:",
                                                                     "Open Model",
                                                                     JOptionPane.QUESTION_MESSAGE,
                                                                     null,
                                                                     models,
                                                                     models[0]);

            return (String) selectedModel;
        }

        return JOptionPane.showInputDialog(getViewer(), "Enter a file name for the model:");
    }

    /**
     * Asks the persistence server for the names of the model files it stores.
     */
    private String[] listServerModels()
    throws IOException {
        try (final Socket socket = new Socket("localhost", PORT)) {
            final ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();

            final ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

            out.writeObject(PersistenceCommand.LIST);
            out.flush();

            return (String[]) in.readObject();
        }
        catch (final ClassNotFoundException ex) {
            throw new IOException(ex);
        }
    }
}
