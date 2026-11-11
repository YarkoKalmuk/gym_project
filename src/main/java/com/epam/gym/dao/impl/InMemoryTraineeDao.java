package com.epam.gym.dao.impl;

import com.epam.gym.dao.TraineeDao;
import com.epam.gym.model.Trainee;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

import java.util.*;

@Repository
public class InMemoryTraineeDao implements TraineeDao {
    private final Map<Long, Trainee> storage;
    private final IdGenerator idGenerator = new IdGenerator();

    public InMemoryTraineeDao(@Qualifier("traineeStorage") Map<Long, Trainee> storage) {
        this.storage = Objects.requireNonNull(storage, "storage is null");
    }

    @Override
    public Trainee create(Trainee entity) {
        if (entity == null || entity.getUserId() != null) {
            throw new IllegalArgumentException("A new trainee must be non-null and have no ID");
        }
        long id = idGenerator.nextId(storage.keySet());
        entity.setUserId(id);
        storage.put(id, entity);
        return entity;
    }

    @Override
    public Optional<Trainee> findById(Long id) {
        IdGenerator.validateId(id);
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<Trainee> findAll() {
        return List.copyOf(storage.values());
    }

    @Override
    public Trainee update(Trainee entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Trainee must be non-null");
        }
        Long id = entity.getUserId();
        IdGenerator.validateId(id);
        if (!storage.containsKey(id)) {
            throw new NoSuchElementException("Trainee not found: " + id);
        }
        storage.put(id, entity);
        return entity;
    }

    @Override
    public void deleteById(Long id) {
        IdGenerator.validateId(id);
        if (storage.remove(id) == null) {
            throw new NoSuchElementException("Trainee not found: " + id);
        }
    }
}
