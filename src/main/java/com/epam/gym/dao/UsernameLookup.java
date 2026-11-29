package com.epam.gym.dao;

@FunctionalInterface
public interface UsernameLookup {
    boolean exists(String username);
}
