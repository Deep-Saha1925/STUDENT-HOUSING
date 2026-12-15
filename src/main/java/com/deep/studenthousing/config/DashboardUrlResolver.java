package com.deep.studenthousing.config;

import com.deep.studenthousing.entity.User;
import com.deep.studenthousing.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Single place that knows "is this visitor logged in?" and "where is their dashboard?". */
@Component
public class DashboardUrlResolver {

    private final UserRepository userRepo;

    public DashboardUrlResolver(UserRepository userRepo) {
        this.userRepo = userRepo;
    }

    public static boolean isLoggedIn(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }

    /** Dashboard URL for the logged-in user, or null for guests / unknown roles. */
    public String urlFor(Authentication auth) {
        if (!isLoggedIn(auth)) return null;
        User user = userRepo.findByEmail(auth.getName());
        if (user == null || user.getRole() == null) return null;
        return switch (user.getRole()) {
            case STUDENT -> "/student/dashboard";
            case OWNER -> "/properties/owner/" + user.getId();
            case ADMIN -> "/admin/dashboard";
            default -> null;
        };
    }
}
