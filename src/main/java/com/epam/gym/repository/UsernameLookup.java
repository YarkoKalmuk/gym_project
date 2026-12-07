package com.epam.gym.repository;

@FunctionalInterface
public interface UsernameLookup {
    boolean exists(String username);
}
