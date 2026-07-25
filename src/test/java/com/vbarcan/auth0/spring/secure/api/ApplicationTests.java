package com.vbarcan.auth0.spring.secure.api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest
class ApplicationTests {

    @Test
    void contextLoads() {
    }

    /**
     * Supplies a completely local OAuth2/OIDC client registration for tests.
     *
     * No request is made to Auth0 during application-context startup.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class TestOAuth2ClientConfiguration {

        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            ClientRegistration auth0Registration =
                    ClientRegistration.withRegistrationId("auth0")
                            .clientId("test-web-client-id")
                            .clientSecret("test-web-client-secret")
                            .clientAuthenticationMethod(
                                    ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                            .authorizationGrantType(
                                    AuthorizationGrantType.AUTHORIZATION_CODE)
                            .redirectUri(
                                    "{baseUrl}/login/oauth2/code/{registrationId}")
                            .scope("openid", "profile", "email")
                            .authorizationUri(
                                    "https://auth0.test.invalid/authorize")
                            .tokenUri(
                                    "https://auth0.test.invalid/oauth/token")
                            .userInfoUri(
                                    "https://auth0.test.invalid/userinfo")
                            .userNameAttributeName(IdTokenClaimNames.SUB)
                            .jwkSetUri(
                                    "https://auth0.test.invalid/.well-known/jwks.json")
                            .clientName("Test Auth0")
                            .build();

            return new InMemoryClientRegistrationRepository(
                    auth0Registration);
        }
    }
}
