package com.epam.gym.repository;

import com.epam.gym.model.Role;
import com.epam.gym.model.UserAccount;

import java.util.Optional;

public interface UserAccountRepository extends UsernameLookup {
    Optional<String> findPasswordHash(String username);

    Optional<String> findPasswordHash(String username, Role role);

    Optional<UserAccount> findAccount(String username);

    boolean replacePassword(String username, String currentHash, String newHash);

    void changeActiveState(String username, boolean active);
}
