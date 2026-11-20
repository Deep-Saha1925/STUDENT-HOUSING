package com.deep.studenthousing.config;

import com.deep.studenthousing.entity.Role;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Normal email + password check, followed by a check that the role picked in the
 * login dropdown matches the account's real role.
 *
 * The role is compared only AFTER the password is verified, so someone without the
 * password cannot use this form to find out which role an email belongs to.
 */
public class RoleAwareAuthenticationProvider extends DaoAuthenticationProvider {

    public RoleAwareAuthenticationProvider(UserDetailsService userDetailsService,
                                           PasswordEncoder passwordEncoder) {
        setUserDetailsService(userDetailsService);
        setPasswordEncoder(passwordEncoder);
    }

    @Override
    protected void additionalAuthenticationChecks(UserDetails userDetails,
                                                  UsernamePasswordAuthenticationToken authentication)
            throws AuthenticationException {

        // 1. Password check (throws BadCredentialsException if wrong).
        super.additionalAuthenticationChecks(userDetails, authentication);

        // 2. Role check.
        Role selected = null;
        if (authentication.getDetails() instanceof RoleAuthenticationDetails details) {
            selected = details.getSelectedRole();
        }

        String requiredAuthority = selected == null ? null : "ROLE_" + selected.name();
        boolean matches = requiredAuthority != null && userDetails.getAuthorities().stream()
                .anyMatch(a -> requiredAuthority.equals(a.getAuthority()));

        if (!matches) {
            throw new RoleMismatchException(
                    "Selected role does not match this account's role.", selected);
        }
    }
}
