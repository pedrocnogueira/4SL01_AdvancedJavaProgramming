package fr.tp.inf112.projects.robotsim.net;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.logging.Logger;

public class HelloWorldClient {

    private static final Logger LOGGER = Logger.getLogger(HelloWorldClient.class.getName());

    private static final int PORT = 3000;

    public static void main(String[] args) throws IOException {

        try(Socket socket = new Socket("localhost", PORT);) {
            final BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            final PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

            out.println("my message");

            final String msg = in.readLine();
            LOGGER.info("The server returned: " + msg);
        }

    }


}
