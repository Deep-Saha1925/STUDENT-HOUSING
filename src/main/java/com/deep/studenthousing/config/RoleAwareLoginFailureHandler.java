package com.deep.studenthousing.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import java.io.IOException;

/**
 * Sends a failed login back to /login. A wrong-role failure gets ?error=role (plus the
 * role that was chosen, so the dropdown keeps it); everything else keeps the old
 * ?error=true. Both start with "/login?error", which LoginRateLimitFilter relies on
 * to count failed attempts, so wrong-role attempts count towards the lockout too.
 */
public class RoleAwareLoginFailureHandler implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(HttpServletRequest request,
                                        HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {

        String target = request.getContextPath() + "/login?error=true";

        if (exception instanceof RoleMismatchException mismatch) {
            target = request.getContextPath() + "/login?error=role";
            if (mismatch.getSelectedRole() != null) {
                target += "&role=" + mismatch.getSelectedRole().name();
            }
        } else {
            // Keep the dropdown on the role the person chose after a wrong password.
            var selected = new RoleAuthenticationDetails(request).getSelectedRole();
            if (selected != null) {
                target += "&role=" + selected.name();
            }
        }

        response.sendRedirect(target);
    }
}
