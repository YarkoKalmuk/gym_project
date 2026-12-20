package com.epam.gym.web.controller;

import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.Role;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;

final class RestCredentials {
    private static final String BASIC_PREFIX = "Basic ";

    private RestCredentials() {
    }

    static Credentials fromAuthorization(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0,
                BASIC_PREFIX, 0, BASIC_PREFIX.length())) {
            throw new SecurityException("Authentication is required");
        }
        String decoded;
        try {
            decoded = new String(Base64.getDecoder().decode(authorization.substring(BASIC_PREFIX.length())),
                    StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            throw new SecurityException("Invalid credentials or access denied");
        }
        int separator = decoded.indexOf(':');
        if (separator < 1 || separator == decoded.length() - 1) {
            throw new SecurityException("Invalid credentials or access denied");
        }
        return new Credentials(decoded.substring(0, separator), decoded.substring(separator + 1));
    }

    static void requirePathOwner(String username, Credentials credentials) {
        if (!Objects.equals(username, credentials.username())) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }

    static void requireRole(Credentials credentials, String username, Role role, GymFacade gym) {
        requirePathOwner(username, credentials);
        boolean matches = role == Role.TRAINEE ? gym.matchesTrainee(credentials) : gym.matchesTrainer(credentials);
        if (!matches) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }

    static void requireAny(Credentials credentials, GymFacade gym) {
        if (!gym.matchesAny(credentials)) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }

    static void requireParticipant(Credentials credentials, String traineeUsername,
                                   String trainerUsername, GymFacade gym) {
        boolean matches = Objects.equals(credentials.username(), traineeUsername) ? gym.matchesTrainee(credentials)
                : Objects.equals(credentials.username(), trainerUsername) && gym.matchesTrainer(credentials);
        if (!matches) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }
}
