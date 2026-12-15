package com.epam.gym.entity;

import jakarta.persistence.*;

import org.hibernate.Hibernate;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.JOINED)
@DynamicUpdate
public abstract class User {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "users_sequence")
    @SequenceGenerator(name = "users_sequence", sequenceName = "users_seq", allocationSize = 25)
    @Column(name = "id")
    private Long userId;

    @Column(name = "first_name", nullable = false)
    private String firstName;
    @Column(name = "last_name", nullable = false)
    private String lastName;
    @Column(nullable = false, unique = true)
    private String username;
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
    @Column(nullable = false)
    private boolean active;

    @Transient
    private String password;

    protected User() {
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String value) {
        firstName = value;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String value) {
        lastName = value;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String value) {
        username = value;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean value) {
        active = value;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String value) {
        password = value;
    }

    public void initializeAccount(User profile, String passwordHash) {
        setUsername(profile.getUsername());
        this.passwordHash = passwordHash;
        updateAccount(profile);
    }

    public void updateAccount(User profile) {
        setFirstName(profile.getFirstName());
        setLastName(profile.getLastName());
        setActive(profile.isActive());
    }

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || Hibernate.getClass(this) != Hibernate.getClass(other)) {
            return false;
        }
        Long id = getUserId();
        return id != null && id.equals(((User) other).getUserId());
    }

    @Override
    public final int hashCode() {
        // IDs are assigned after construction, so the hash must stay stable.
        return Hibernate.getClass(this).hashCode();
    }
}
