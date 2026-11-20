package com.deep.studenthousing.config;

import com.deep.studenthousing.entity.Role;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

import java.util.Locale;

/**
 * Carries the role the person picked in the login dropdown (ADMIN / STUDENT / OWNER)
 * alongside the usual web details (IP, session id). The value is only a claim made by
 * the browser: RoleAwareAuthenticationProvider compares it against the role stored
 * in the database.
 */
public class RoleAuthenticationDetails extends WebAuthenticationDetails {

    private final Role selectedRole;

    public RoleAuthenticationDetails(HttpServletRequest request) {
        super(request);
        this.selectedRole = parse(request.getParameter("role"));
    }

    public Role getSelectedRole() {
        return selectedRole;
    }

    private static Role parse(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return Role.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
