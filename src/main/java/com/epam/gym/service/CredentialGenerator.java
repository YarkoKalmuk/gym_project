package com.epam.gym.service;

import com.epam.gym.repository.UsernameLookup;
import com.epam.gym.repository.Role;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.function.Supplier;
import java.util.logging.Logger;

@Component
public class CredentialGenerator {
    private static final Logger LOG = Logger.getLogger(CredentialGenerator.class.getName());
    private static final int MAX_ATTEMPTS = 3;
    private static final String UNIQUE_VIOLATION = "23505";
    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private final SecureRandom random = new SecureRandom();
    private final UsernameLookup usernames;

    public CredentialGenerator(UsernameLookup usernames) {
        this.usernames = usernames;
    }

    public String generateUsername(String firstName, String lastName) {
        String base = baseUsername(firstName, lastName);
        String candidate = base;
        int suffix = 1;
        while (usernames.exists(candidate)) {
            candidate = base + suffix++;
        }
        return candidate;
    }

    public void requireRoleAvailable(String firstName, String lastName, Role requestedRole) {
        String base = baseUsername(firstName, lastName);
        Role otherRole = requestedRole == Role.TRAINEE ? Role.TRAINER : Role.TRAINEE;
        if (usernames.existsInRole(base, otherRole)) {
            throw new IllegalArgumentException("An account cannot be registered in both roles");
        }
    }

    private static String baseUsername(String firstName, String lastName) {
        if (firstName == null || firstName.isBlank() || lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("First name and last name are required to generate a username");
        }
        return firstName.strip() + "." + lastName.strip();
    }

    public String generatePassword() {
        var password = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            password.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
        }
        return password.toString();
    }

    <T> T register(Supplier<T> create) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            return create.get();
        }
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return create.get();
            } catch (RuntimeException exception) {
                if (!isUniqueViolation(exception)) {
                    throw exception;
                }
                LOG.fine("Registration encountered a concurrent username allocation");
            }
        }
        throw new IllegalStateException("Could not allocate a unique username");
    }

    private static boolean isUniqueViolation(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && UNIQUE_VIOLATION.equals(sqlException.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
