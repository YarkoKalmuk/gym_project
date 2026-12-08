package com.epam.gym.web.controller;

import com.epam.gym.model.Credentials;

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
        try {
            String decoded = new String(Base64.getDecoder().decode(authorization.substring(BASIC_PREFIX.length())),
                    StandardCharsets.UTF_8);
            int separator = decoded.indexOf(':');
            if (separator < 1 || separator == decoded.length() - 1) {
                throw new IllegalArgumentException("Invalid Basic authorization value");
            }
            return new Credentials(decoded.substring(0, separator), decoded.substring(separator + 1));
        } catch (IllegalArgumentException exception) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }

    static void requirePathOwner(String username, Credentials credentials) {
        if (!Objects.equals(username, credentials.username())) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }
}
