package com.vbarcan.auth0.spring.secure.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main application entry.
 * IMPORTANT: keep this class in the *root* package
 * (com.vbarcan.auth0.spring.secure.api) so Spring scans subpackages
 * like .config and .controller automatically.
 */
@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
