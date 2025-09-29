package com.vbarcan.auth0.spring.secure.api.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Minimal service for:
 * 1) Fetching a Management API access token via client_credentials
 * 2) Creating a user in Auth0 (password DB connection)
 *
 * Notes:
 * - Your M2M app must be authorized on the Auth0 Management API with scopes:
 *   create:users, read:users
 * - The "connection" below should match the name of your DB connection, typically:
 *   "Username-Password-Authentication"
 */
@Service
public class Auth0ManagementService {

    private final WebClient webClient;

    @Value("${auth0.domain}")
    private String domain;

    @Value("${auth0.management.client-id}")
    private String clientId;

    @Value("${auth0.management.client-secret}")
    private String clientSecret;

    @Value("${auth0.management.audience}")
    private String audience;

    // Change this if your DB connection has a different name
    private static final String DEFAULT_DB_CONNECTION = "Username-Password-Authentication";

    public Auth0ManagementService(WebClient webClient) {
        this.webClient = webClient;
    }

    /**
     * Get a Management API token using client_credentials.
     */
    public Mono<String> getManagementToken() {
        String tokenUrl = "https://" + domain + "/oauth/token";

        return webClient.post()
                .uri(tokenUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {
                          "client_id": "%s",
                          "client_secret": "%s",
                          "audience": "%s",
                          "grant_type": "client_credentials"
                        }
                        """.formatted(clientId, clientSecret, audience))
                .retrieve()
                .bodyToMono(TokenResponse.class)
                .map(TokenResponse::access_token);
    }

    /**
     * Create a database user in Auth0.
     * @param email    new user's email
     * @param password new user's password (must meet tenant password policy)
     */
    public Mono<UserResponse> createDbUser(String email, String password) {
        String createUserUrl = "https://" + domain + "/api/v2/users";

        return getManagementToken()
                .flatMap(token ->
                        webClient.post()
                                .uri(createUserUrl)
                                .contentType(MediaType.APPLICATION_JSON)
                                .headers(h -> h.setBearerAuth(token))
                                .bodyValue("""
                                        {
                                          "email": "%s",
                                          "password": "%s",
                                          "connection": "%s",
                                          "email_verified": false
                                        }
                                        """.formatted(email, password, DEFAULT_DB_CONNECTION))
                                .retrieve()
                                .bodyToMono(UserResponse.class)
                );
    }


    public Mono<String> listUsers() {
        String url = "https://" + domain + "/api/v2/users";

        return getManagementToken()
                .flatMap(token -> webClient.get()
                        .uri(url)
                        .headers(h -> h.setBearerAuth(token))
                        .retrieve()
                        .bodyToMono(String.class)   // return raw JSON array as string
                );
    }


    // --- Minimal DTOs for JSON mapping ---

    record TokenResponse(String access_token, String token_type, Long expires_in) {}

    public record UserResponse(String user_id, String email, Boolean email_verified) {}
}
