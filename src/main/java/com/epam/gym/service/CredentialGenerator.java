package com.epam.gym.service;

import com.epam.gym.dao.UsernameLookup;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class CredentialGenerator {
    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private final SecureRandom random = new SecureRandom();
    private final UsernameLookup usernames;

    public CredentialGenerator(UsernameLookup usernames) {
        this.usernames = usernames;
    }

    public String generateUsername(String firstName, String lastName) {
        if (firstName == null || firstName.isBlank() || lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("First name and last name are required to generate a username");
        }
        String base = firstName.strip() + "." + lastName.strip();
        String candidate = base;
        int suffix = 1;
        while (usernames.exists(candidate)) {
            candidate = base + suffix++;
        }
        return candidate;
    }

    public String generatePassword() {
        var password = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            password.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
        }
        return password.toString();
    }
}
