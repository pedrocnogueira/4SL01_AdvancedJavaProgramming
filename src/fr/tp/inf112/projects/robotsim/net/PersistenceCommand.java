package fr.tp.inf112.projects.robotsim.net;

/**
 * Commands that a client can send to the {@link FactoryPersistenceServer} that are
 * not themselves data (a model id or a factory). Enums are serializable, so an
 * instance can be written over the socket and recognised by the server with an
 * {@code instanceof} check.
 */
public enum PersistenceCommand {

    /** Ask the server for the names of the model files in its working directory. */
    LIST
}
