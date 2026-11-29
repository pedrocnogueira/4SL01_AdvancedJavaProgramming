package fr.tp.slr201.projects.robotsim.service.simulation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the simulation microservice. It runs robotic factory models on
 * the server and exposes them to remote viewers over REST.
 */
@SpringBootApplication
public class SimulationServiceApplication {

    public static void main(final String[] args) {
        SpringApplication.run(SimulationServiceApplication.class, args);
    }
}
