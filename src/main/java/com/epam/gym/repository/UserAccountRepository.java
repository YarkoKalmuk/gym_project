package com.epam.gym.repository;

import com.epam.gym.entity.UserAccount;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class UserAccountRepository implements UsernameLookup {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public boolean exists(String username) {
        return !entityManager.createQuery("select u.id from UserAccount u where u.username = :username", Long.class)
                .setParameter("username", username)
                .getResultList().isEmpty();
    }

    public Optional<String> findPasswordHash(String username, Role role) {
        String entity = role == Role.TRAINEE ? "Trainee" : "Trainer";
        return entityManager.createQuery(
                        "select p.account.passwordHash from " + entity + " p where p.account.username = :username",
                        String.class)
                .setParameter("username", username)
                .getResultList().stream().findFirst();
    }

    public Optional<String> findPasswordHash(String username) {
        return entityManager.createQuery(
                        "select u.passwordHash from UserAccount u where u.username = :username", String.class)
                .setParameter("username", username)
                .getResultList().stream().findFirst();
    }

    @Override
    public boolean existsInRole(String username, Role role) {
        String entity = role == Role.TRAINEE ? "Trainee" : "Trainer";
        return !entityManager.createQuery(
                        "select p.userId from " + entity + " p where lower(p.account.username) = lower(:username)", Long.class)
                .setParameter("username", username)
                .getResultList().isEmpty();
    }

    public boolean replacePassword(String username, String currentHash, String newHash) {
        return entityManager.createQuery("""
                        update UserAccount u set u.passwordHash = :newHash
                        where u.username = :username and u.passwordHash = :currentHash
                        """)
                .setParameter("username", username)
                .setParameter("currentHash", currentHash)
                .setParameter("newHash", newHash)
                .executeUpdate() == 1;
    }

    public void changeActiveState(String username, boolean active) {
        var account = entityManager.createQuery("""
                        from UserAccount u where u.username = :username
                        """, UserAccount.class)
                .setParameter("username", username)
                .getResultList().stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Profile no longer exists"));
        entityManager.refresh(account, LockModeType.PESSIMISTIC_WRITE);
        if (account.isActive() == active) {
            throw new IllegalStateException("Profile already has the requested active state");
        }
        account.setActive(active);
    }
}
