package com.vbarcan.auth0.spring.secure.api.controller;

import com.vbarcan.auth0.spring.secure.api.service.Auth0ManagementService;
import com.vbarcan.auth0.spring.secure.api.service.Auth0ManagementService.UserResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final Auth0ManagementService managementService;

    public AdminController(Auth0ManagementService managementService) {
        this.managementService = managementService;
    }

    /**
     * Test endpoint: create a user in Auth0.
     */
    @PostMapping("/users")
    public ResponseEntity<UserResponse> createUser(@RequestBody CreateUserRequest req) {
        // Call the service (reactive), block to get result, return as plain response
        UserResponse user = managementService.createDbUser(req.email(), req.password())
                .block();
        return ResponseEntity.ok(user);
    }

    @GetMapping("/users")
    public ResponseEntity<String> listUsers() {
        String body = managementService.listUsers().block(); // unwrap Mono<String>
        return ResponseEntity.ok(body);
    }

    // Request body DTO
    record CreateUserRequest(String email, String password) {}
}
