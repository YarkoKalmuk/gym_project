package com.epam.gym.service;

import org.junit.jupiter.api.Test;
import com.epam.gym.repository.Role;
import com.epam.gym.repository.UsernameLookup;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CredentialGeneratorTest {
    private final Set<String> usernames = new HashSet<>();
    private final CredentialGenerator generator = new CredentialGenerator(usernames::contains);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void requiresBothNames(String name) {
        assertThrows(IllegalArgumentException.class, () -> generator.generateUsername(name, "Smith"));
        assertThrows(IllegalArgumentException.class, () -> generator.generateUsername("John", name));
    }

    @Test
    void trimsNamesAndFindsFirstFreeSuffix() {
        usernames.add("John.Smith");
        usernames.add("John.Smith2");
        assertEquals("John.Smith1", generator.generateUsername(" John ", " Smith "));
    }

    @Test
    void rejectsRegistrationWhenTheBaseUsernameExistsInTheOtherRole() {
        var lookup = new UsernameLookup() {
            @Override
            public boolean exists(String username) {
                return false;
            }

            @Override
            public boolean existsInRole(String username, Role role) {
                return username.equals("John.Smith") && role == Role.TRAINER;
            }
        };
        var roleGuard = new CredentialGenerator(lookup);
        assertThrows(IllegalArgumentException.class,
                () -> roleGuard.requireRoleAvailable("John", "Smith", Role.TRAINEE));
        assertDoesNotThrow(() -> roleGuard.requireRoleAvailable("John", "Smith", Role.TRAINER));
    }
}
