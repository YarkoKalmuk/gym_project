package com.epam.gym.model;

public record UserAccount(String username, String passwordHash, Role role, boolean active) {
}
