package fr.tp.slr201.helloworld;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the Hello World Spring Boot microservice. @SpringBootApplication
 * enables component scanning, auto-configuration and the embedded web server.
 */
@SpringBootApplication
public class HelloWorldApplication {

    public static void main(final String[] args) {
        SpringApplication.run(HelloWorldApplication.class, args);
    }
}
