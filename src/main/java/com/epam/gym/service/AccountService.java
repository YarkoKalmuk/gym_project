package com.epam.gym.service;

import com.epam.gym.context.RequestTransactionContext;
import com.epam.gym.model.Credentials;
import com.epam.gym.repository.Role;
import com.epam.gym.repository.UserAccountRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.logging.Logger;

@Service
@Transactional(readOnly = true)
public class AccountService {
    private static final Logger LOG = Logger.getLogger(AccountService.class.getName());
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;

    public AccountService(UserAccountRepository accounts, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean matches(Credentials credentials, Role role) {
        boolean matched = matchingHash(credentials, role).isPresent();
        if (!matched) {
            LOG.warning(withTransactionId("Gym authentication rejected"));
        }
        return matched;
    }

    public boolean matchesAny(Credentials credentials) {
        boolean matched = matchingHashAny(credentials).isPresent();
        if (!matched) {
            LOG.warning(withTransactionId("Gym authentication rejected"));
        }
        return matched;
    }

    @Transactional
    public void changePassword(Credentials credentials, String newPassword) {
        String currentHash = matchingHashAny(credentials).orElseThrow(AccountService::authenticationFailure);
        requireNewPassword(newPassword);
        if (!accounts.replacePassword(credentials.username(), currentHash, passwordEncoder.encode(newPassword))) {
            throw new IllegalStateException("Password was changed by another operation");
        }
    }

    @Transactional
    public void changePassword(Credentials credentials, Role role, String newPassword) {
        String currentHash = requireAuthentication(credentials, role);
        requireNewPassword(newPassword);
        if (!accounts.replacePassword(credentials.username(), currentHash, passwordEncoder.encode(newPassword))) {
            throw new IllegalStateException("Password was changed by another operation");
        }
    }

    @Transactional
    public void changeActiveState(Credentials credentials, Role role, boolean active) {
        requireAuthentication(credentials, role);
        accounts.changeActiveState(credentials.username(), active);
    }

    private Optional<String> matchingHash(Credentials credentials, Role role) {
        if (credentials == null || credentials.username() == null || credentials.username().isBlank()
                || credentials.password() == null || credentials.password().isBlank()) {
            return Optional.empty();
        }
        return accounts.findPasswordHash(credentials.username(), role)
                .filter(hash -> passwordEncoder.matches(credentials.password(), hash));
    }

    private Optional<String> matchingHashAny(Credentials credentials) {
        if (credentials == null || credentials.username() == null || credentials.username().isBlank()
                || credentials.password() == null || credentials.password().isBlank()) {
            return Optional.empty();
        }
        return accounts.findPasswordHash(credentials.username())
                .filter(hash -> passwordEncoder.matches(credentials.password(), hash));
    }

    private static void requireNewPassword(String newPassword) {
        if (newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("New password is required");
        }
    }

    String requireAuthentication(Credentials credentials, Role role) {
        return matchingHash(credentials, role).orElseThrow(AccountService::authenticationFailure);
    }

    static SecurityException authenticationFailure() {
        LOG.warning(withTransactionId("Gym authentication rejected"));
        return new SecurityException("Invalid credentials or access denied");
    }

    private static String withTransactionId(String message) {
        String transactionId = RequestTransactionContext.get();
        return transactionId == null ? message : message + " transactionId=" + transactionId;
    }
}
