package com.epam.gym.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public abstract class User {
    private String firstName;
    private String lastName;
    private String username;
    private String password;
    private boolean active;

    protected User() {
    }
}
