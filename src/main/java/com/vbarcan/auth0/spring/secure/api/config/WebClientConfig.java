package com.vbarcan.auth0.spring.secure.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Exposes a singleton WebClient we can reuse for Auth0 Management API calls.
 */
@Configuration
public class WebClientConfig {

    @Bean
    public WebClient webClient() {
        // A plain WebClient; we'll set the base URL and headers per request.
        return WebClient.builder().build();
    }
}
