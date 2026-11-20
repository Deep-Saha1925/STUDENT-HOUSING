package com.deep.studenthousing.config;

import com.deep.studenthousing.entity.Role;
import org.springframework.security.core.AuthenticationException;

/**
 * Thrown when the password was correct but the account's role is not the one chosen
 * in the login dropdown (or no valid role was chosen).
 */
public class RoleMismatchException extends AuthenticationException {

    private final Role selectedRole;

    public RoleMismatchException(String message, Role selectedRole) {
        super(message);
        this.selectedRole = selectedRole;
    }

    public Role getSelectedRole() {
        return selectedRole;
    }
}
