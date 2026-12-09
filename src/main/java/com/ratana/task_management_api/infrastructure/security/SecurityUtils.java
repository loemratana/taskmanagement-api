package com.ratana.task_management_api.infrastructure.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;



public final class SecurityUtils {
    private SecurityUtils() {
    }

    public static UserPrincipal getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication ==null || !authentication.isAuthenticated() || authentication.getPrincipal() == null) {

            throw new IllegalArgumentException("No authenticated user in security context");
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof UserPrincipal p) {

            return p;

        }

        throw new IllegalStateException(
                "Principal type %s is not a UserPrincipal."
                        .formatted(principal.getClass().getName()));
    }

    public static UUID currentUserId() {
        return getCurrentUser().getId();
    }

    /**
     * The given principal, or the signed-in user when none was passed. Service methods take an optional
     * principal so callers outside a request (tests, jobs) can act as a specific user.
     */
    public static UserPrincipal orCurrentUser(UserPrincipal provided) {
        return provided != null ? provided : getCurrentUser();
    }

}
