package com.deep.studenthousing.controller;

import com.deep.studenthousing.config.DashboardUrlResolver;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    private final DashboardUrlResolver dashboardUrlResolver;

    public LoginController(DashboardUrlResolver dashboardUrlResolver) {
        this.dashboardUrlResolver = dashboardUrlResolver;
    }

    @GetMapping("/login")
    public String loginPage(Authentication authentication) {
        // Already logged in? No reason to show the login form again.
        String dashboard = dashboardUrlResolver.urlFor(authentication);
        if (dashboard != null) return "redirect:" + dashboard;
        return "login";
    }
}
