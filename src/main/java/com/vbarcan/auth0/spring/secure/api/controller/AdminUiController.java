package com.vbarcan.auth0.spring.secure.api.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vbarcan.auth0.spring.secure.api.service.Auth0ManagementService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Map;

/**
 * Thin MVC controller to render an HTML page of Auth0 users.
 * Uses the same ManagementService under the hood, but returns a Thymeleaf view.
 */
@Controller
public class AdminUiController {

    private final Auth0ManagementService managementService;
    private final ObjectMapper objectMapper = new ObjectMapper(); // for JSON -> List<Map<...>>

    public AdminUiController(Auth0ManagementService managementService) {
        this.managementService = managementService;
    }

    @GetMapping("/admin/ui/users")
    public String users(Model model) throws Exception {
        // Get raw JSON array as String (e.g., [{"user_id": "...", "email": "..."}...])
        String json = managementService.listUsers().block();

        // Parse to a generic list of maps so Thymeleaf can iterate over it
        List<Map<String, Object>> users =
                objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});

        model.addAttribute("users", users);
        return "admin/users"; // renders templates/admin/users.html
    }
}
