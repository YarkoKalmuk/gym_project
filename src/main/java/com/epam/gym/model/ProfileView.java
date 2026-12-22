package com.epam.gym.model;

import com.epam.gym.entity.User;

import java.util.List;

public record ProfileView<T extends User, P extends User>(T profile, List<P> assignments) {
    public ProfileView {
        assignments = List.copyOf(assignments);
    }
}
