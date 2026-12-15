package com.epam.gym.repository.impl;

import com.epam.gym.repository.UserAccountRepository;
import com.epam.gym.model.Role;

import com.epam.gym.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JpaUserAccountRepository implements UserAccountRepository {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public boolean exists(String username) {
        return !entityManager.createQuery("select u.userId from User u where u.username = :username", Long.class)
                .setParameter("username", username)
                .getResultList().isEmpty();
    }

    @Override
    public Optional<String> findPasswordHash(String username, Role role) {
        String entity = role == Role.TRAINEE ? "Trainee" : "Trainer";
        return entityManager.createQuery(
                        "select p.passwordHash from " + entity + " p where p.username = :username",
                        String.class)
                .setParameter("username", username)
                .getResultList().stream().findFirst();
    }

    @Override
    public Optional<String> findPasswordHash(String username) {
        return entityManager.createQuery(
                        "select u.passwordHash from User u where u.username = :username", String.class)
                .setParameter("username", username)
                .getResultList().stream().findFirst();
    }

    @Override
    public boolean existsInRole(String username, Role role) {
        String entity = role == Role.TRAINEE ? "Trainee" : "Trainer";
        return !entityManager.createQuery(
                        "select p.userId from " + entity + " p where lower(p.username) = lower(:username)", Long.class)
                .setParameter("username", username)
                .getResultList().isEmpty();
    }

    @Override
    public boolean replacePassword(String username, String currentHash, String newHash) {
        return entityManager.createQuery("""
                        update User u set u.passwordHash = :newHash
                        where u.username = :username and u.passwordHash = :currentHash
                        """)
                .setParameter("username", username)
                .setParameter("currentHash", currentHash)
                .setParameter("newHash", newHash)
                .executeUpdate() == 1;
    }

    @Override
    public void changeActiveState(String username, boolean active) {
        var account = entityManager.createQuery("""
                        from User u where u.username = :username
                        """, User.class)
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
