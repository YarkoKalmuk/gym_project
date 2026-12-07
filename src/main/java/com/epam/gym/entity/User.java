package com.epam.gym.entity;

import jakarta.persistence.*;

import org.hibernate.Hibernate;

@MappedSuperclass
public abstract class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long userId;

    @OneToOne(optional = false, cascade = {CascadeType.PERSIST, CascadeType.REMOVE})
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccount account = new UserAccount();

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
        return account.getFirstName();
    }

    public void setFirstName(String value) {
        account.setFirstName(value);
    }

    public String getLastName() {
        return account.getLastName();
    }

    public void setLastName(String value) {
        account.setLastName(value);
    }

    public String getUsername() {
        return account.getUsername();
    }

    public void setUsername(String value) {
        account.setUsername(value);
    }

    public boolean isActive() {
        return account.isActive();
    }

    public void setActive(boolean value) {
        account.setActive(value);
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String value) {
        password = value;
    }

    public void initializeAccount(User profile, String passwordHash) {
        setUsername(profile.getUsername());
        account.setPasswordHash(passwordHash);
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
