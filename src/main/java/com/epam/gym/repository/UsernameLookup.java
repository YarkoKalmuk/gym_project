package com.epam.gym.repository;

import com.epam.gym.model.Role;

@FunctionalInterface
public interface UsernameLookup {
    boolean exists(String username);

    default boolean existsInRole(String username, Role role) {
        return false;
    }
}
