package com.epam.gym.repository;

@FunctionalInterface
public interface UsernameLookup {
    boolean exists(String username);

    default boolean existsInRole(String username, Role role) {
        return false;
    }
}
