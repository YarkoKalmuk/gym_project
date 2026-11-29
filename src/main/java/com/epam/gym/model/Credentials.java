package com.epam.gym.model;

public record Credentials(String username, String password) {
    @Override
    public String toString() {
        return "Credentials[redacted]";
    }
}
