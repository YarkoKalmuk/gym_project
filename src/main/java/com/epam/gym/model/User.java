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

    public abstract Long getUserId();

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        Long id = getUserId();
        return id != null && id.equals(((User) other).getUserId());
    }

    @Override
    public final int hashCode() {
        // IDs are assigned after construction, so the hash must stay stable.
        return getClass().hashCode();
    }
}
