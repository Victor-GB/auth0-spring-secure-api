package com.vbarcan.auth0.spring.secure.api.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class HomeController {

    /**
     * Public home page (no login required).
     */
    @GetMapping("/")
    public String home() {
        return "home"; // will render home.html
    }

    /**
     * Secured profile page (requires login).
     * The @AuthenticationPrincipal OidcUser is automatically populated
     * with data from the Auth0 ID token (name, email, etc.).
     */
    @GetMapping("/profile")
    public String profile(Model model, @AuthenticationPrincipal OidcUser oidcUser) {
        model.addAttribute("user", oidcUser);
        return "profile"; // will render profile.html
    }
    @GetMapping("/me/roles")
    @ResponseBody
    public String roles(org.springframework.security.core.Authentication authentication) {
        if (authentication == null) return "no authentication";
        return authentication.getAuthorities().toString();
    }


}
