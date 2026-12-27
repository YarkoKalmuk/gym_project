package com.epam.gym.web.controller;

import com.epam.gym.model.Credentials;
import com.epam.gym.model.Role;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.util.Objects;

final class RestCredentials {
    private RestCredentials() {
    }

    static Credentials requireRole(Authentication authentication, String username, Role role) {
        if (!hasRole(authentication, role) || !Objects.equals(username, authentication.getName())) {
            throw new AccessDeniedException("Access denied");
        }
        return caller(authentication);
    }

    static Credentials requireParticipant(Authentication authentication, String traineeUsername,
                                          String trainerUsername) {
        boolean participant = hasRole(authentication, Role.TRAINEE)
                && Objects.equals(authentication.getName(), traineeUsername)
                || hasRole(authentication, Role.TRAINER)
                && Objects.equals(authentication.getName(), trainerUsername);
        if (!participant) {
            throw new AccessDeniedException("Access denied");
        }
        return caller(authentication);
    }

    static Credentials caller(Authentication authentication) {
        return new Credentials(authentication.getName(), null);
    }

    private static boolean hasRole(Authentication authentication, Role role) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role.name()));
    }
}
