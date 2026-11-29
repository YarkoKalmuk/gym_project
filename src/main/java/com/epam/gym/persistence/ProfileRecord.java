package com.epam.gym.persistence;

import com.epam.gym.model.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.OneToOne;
import org.springframework.security.crypto.password.PasswordEncoder;

@MappedSuperclass
abstract class ProfileRecord extends DatabaseRecord {
    @OneToOne(optional = false, cascade = {CascadeType.PERSIST, CascadeType.REMOVE})
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    UserAccount account = new UserAccount();

    void initializeAccount(User profile, PasswordEncoder encoder) {
        account.username = profile.getUsername();
        account.passwordHash = encoder.encode(profile.getPassword());
        updateAccount(profile);
    }

    void updateAccount(User profile) {
        account.firstName = profile.getFirstName();
        account.lastName = profile.getLastName();
        account.active = profile.isActive();
    }

    void copyAccountTo(User profile) {
        profile.setFirstName(account.firstName);
        profile.setLastName(account.lastName);
        profile.setUsername(account.username);
        profile.setActive(account.active);
    }
}
