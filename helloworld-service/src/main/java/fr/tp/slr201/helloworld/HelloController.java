package fr.tp.slr201.helloworld;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A REST controller. @RestController makes every method return the response body
 * directly (serialized), and @GetMapping maps an HTTP GET to a method.
 */
@RestController
public class HelloController {

    @GetMapping("/hello")
    public String hello(@RequestParam(value = "name", defaultValue = "World") final String name) {
        return "Hello " + name + "!";
    }
}
