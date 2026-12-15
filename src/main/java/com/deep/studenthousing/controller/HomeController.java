package com.deep.studenthousing.controller;

import com.deep.studenthousing.config.DashboardUrlResolver;
import com.deep.studenthousing.entity.Property;
import com.deep.studenthousing.entity.Role;
import com.deep.studenthousing.service.NoticeService;
import com.deep.studenthousing.service.PropertyService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class HomeController {

    private final PropertyService propertyService;
    private final NoticeService noticeService;
    private final DashboardUrlResolver dashboardUrlResolver;

    public HomeController(PropertyService propertyService, NoticeService noticeService, DashboardUrlResolver dashboardUrlResolver) {
        this.propertyService = propertyService;
        this.noticeService = noticeService;
        this.dashboardUrlResolver = dashboardUrlResolver;
    }

    @GetMapping("/")
    public String index(@RequestParam(value = "city", required = false) String city,
                        @RequestParam(value = "rent", required = false) String rentStr,
                        Model model,
                        Authentication authentication) {

        model.addAttribute("message", "Welcome to Student Housing Finder");

        // Drives the "Find Near Me" bar on the landing page — the feature is
        // gated to logged-in users (the UI shows a login prompt otherwise, and
        // PropertyController re-checks server-side).
        model.addAttribute("loggedIn", DashboardUrlResolver.isLoggedIn(authentication));
        // Navbar / hero button target for logged-in users (null for guests).
        model.addAttribute("dashboardUrl", dashboardUrlResolver.urlFor(authentication));

        // Admin notices for the banner at the top of the page (guests see only "ALL" notices).
        try {
            model.addAttribute("notices", noticeService.visibleFor(roleOf(authentication)));
        } catch (Exception e) {
            model.addAttribute("notices", List.of());
        }

        if (city != null && city.trim().isEmpty()) city = null;

        Double rent = null;
        if (rentStr != null && !rentStr.trim().isEmpty()) {
            try { rent = Double.parseDouble(rentStr); }
            catch (NumberFormatException ignored) {}
        }

        try {
            // Public landing page — no gender filter applied here (null = don't restrict).
            List<Property> properties = propertyService.searchProperties(city, rent, null, null)
                    .stream()
                    .filter(Property::isAvailable)
                    .limit(6)
                    .toList();

            // Guests (not logged in) only get a preview — the rest is behind login.
            // Logged-in visitors (any role) see the full list.
            boolean guestLimited = authentication == null && properties.size() > SearchController.GUEST_PREVIEW_LIMIT;
            model.addAttribute("guestLimited", guestLimited);
            model.addAttribute("hiddenCount", guestLimited ? properties.size() - SearchController.GUEST_PREVIEW_LIMIT : 0);
            if (guestLimited) {
                properties = properties.stream().limit(SearchController.GUEST_PREVIEW_LIMIT).toList();
            }

            model.addAttribute("properties", properties);
        } catch (Exception e) {
            model.addAttribute("properties", List.of());
            model.addAttribute("guestLimited", false);
            model.addAttribute("hiddenCount", 0);
        }

        model.addAttribute("city", city);
        model.addAttribute("rent", rent);
        return "index";
    }

    /** Maps the logged-in user's authority (ROLE_STUDENT etc.) to our Role enum; null for guests. */
    private Role roleOf(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) return null;
        for (var a : authentication.getAuthorities()) {
            String name = a.getAuthority().replace("ROLE_", "");
            try { return Role.valueOf(name); } catch (IllegalArgumentException ignored) {}
        }
        return null;
    }
}
