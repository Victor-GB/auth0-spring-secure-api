package com.vbarcan.auth0.spring.secure.api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.http.SessionCreationPolicy;


import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;

import java.util.*;
import java.util.stream.Collectors;



@Configuration
public class SecurityConfig {
    @Value("${APP_ADMIN_USERNAME}")
    private String adminUsername;

    @Value("${APP_ADMIN_PASSWORD}")
    private String adminPassword;
    /**
     * Defines the main HTTP security rules for the app.
     * - Public: "/" (home) and common static resource folders
     * - Secured: everything else
     * - Enables OAuth2 login with the provider defined in application.yml (Auth0)
     * - Enables logout that redirects back to "/"
     */

    @Order(0)
    @Profile("dev")
    @Bean
    public SecurityFilterChain adminSecurity(HttpSecurity http) throws Exception {
        System.out.println(">>> DEV adminSecurity chain ACTIVE for /admin/** (order 0)");

        var basicEntryPoint = new org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint();
        basicEntryPoint.setRealmName("AdminRealm");
        basicEntryPoint.afterPropertiesSet();

        return http
                .securityMatcher("/admin/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)) // <-- add this
                .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("ADMIN"))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(basicEntryPoint))
                .httpBasic(org.springframework.security.config.Customizer.withDefaults())
                .oauth2Login(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .build();
    }



    @Bean
    public OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService() {
        // Delegate to the default loader first
        OidcUserService delegate = new OidcUserService();

        return (OidcUserRequest userRequest) -> {
            OidcUser oidc = delegate.loadUser(userRequest);

            // 1) Pull roles from our custom namespaced claim
            Object claim = oidc.getClaims().get("https://spring-boot.example.com/roles");
            List<String> roles = (claim instanceof Collection<?> c)
                    ? c.stream().map(String::valueOf).toList()
                    : (claim == null ? List.of() : List.of(String.valueOf(claim)));

            // 2) Convert to Spring authorities (ROLE_ prefix)
            Set<GrantedAuthority> mapped =
                    roles.stream()
                            .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                            .collect(Collectors.toSet());

            // 3) Keep existing authorities too (scopes, etc.)
            mapped.addAll(oidc.getAuthorities());

            // 4) Return a new OidcUser with merged authorities
            return new DefaultOidcUser(mapped, oidc.getIdToken(), oidc.getUserInfo());
        };
    }
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/css/**", "/js/**", "/images/**").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .oauth2Login(o -> o.userInfoEndpoint(u -> u.oidcUserService(oidcUserService())))
                .logout(l -> l.logoutSuccessUrl("/").permitAll());
        return http.build();
    }


    @Bean
    public PasswordEncoder passwordEncoder() {
        return new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(
            PasswordEncoder encoder) {

        var admin = User
                .withUsername(adminUsername)
                .password(encoder.encode(adminPassword))
                .roles("ADMIN")
                .build();


        return new org.springframework.security.provisioning.InMemoryUserDetailsManager(admin);
    }


}
