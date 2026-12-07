package com.epam.gym.dao.impl;

import com.epam.gym.repository.TrainerRepository;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Trainee;
import org.springframework.beans.factory.annotation.Qualifier;

import java.util.*;

public class InMemoryTrainerDao implements TrainerRepository {
    private final Map<Long, Trainer> storage;
    private final IdGenerator idGenerator = new IdGenerator();

    public InMemoryTrainerDao(@Qualifier("trainerStorage") Map<Long, Trainer> storage) {
        this.storage = Objects.requireNonNull(storage, "storage is null");
    }

    @Override
    public Trainer create(Trainer entity) {
        if (entity == null || entity.getUserId() != null) {
            throw new IllegalArgumentException("A new trainer must be non-null and have no ID");
        }
        long id = idGenerator.nextId(storage.keySet());
        entity.setUserId(id);
        storage.put(id, entity);
        return entity;
    }

    @Override
    public Optional<Trainer> findById(Long id) {
        IdGenerator.validateId(id);
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<Trainer> findAll() {
        return List.copyOf(storage.values());
    }

    @Override
    public Trainer update(Trainer entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Trainer must be non-null");
        }
        Long id = entity.getUserId();
        IdGenerator.validateId(id);
        if (!storage.containsKey(id)) {
            throw new NoSuchElementException("Trainer not found: " + id);
        }
        storage.put(id, entity);
        return entity;
    }

    @Override
    public Trainer requireByUsername(String username) {
        return storage.values().stream().filter(profile -> username.equals(profile.getUsername()))
                .findFirst().orElseThrow();
    }

    @Override
    public List<Trainee> assignedTrainees(Long trainerId) {
        throw new UnsupportedOperationException("Assignments require the Hibernate repository");
    }

    @Override
    public List<Trainer> unassignedTrainers(Long traineeId) {
        throw new UnsupportedOperationException("Assignments require the Hibernate repository");
    }
}
