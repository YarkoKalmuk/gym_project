package com.epam.gym.dao.impl;

import com.epam.gym.dao.TrainingDao;
import com.epam.gym.model.Training;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class InMemoryTrainingDao implements TrainingDao {
    private final Map<Long, Training> storage;
    private final IdGenerator idGenerator = new IdGenerator();

    public InMemoryTrainingDao(@Qualifier("trainingStorage") Map<Long, Training> storage) {
        this.storage = java.util.Objects.requireNonNull(storage, "storage is null");
    }

    @Override
    public Training create(Training entity) {
        if (entity == null || entity.getId() != null) {
            throw new IllegalArgumentException("A new training must be non-null and have no ID");
        }
        long id = idGenerator.nextId(storage.keySet());
        entity.setId(id);
        storage.put(id, entity);
        return entity;
    }

    @Override
    public Optional<Training> findById(Long id) {
        IdGenerator.validateId(id);
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<Training> findAll() {
        return List.copyOf(storage.values());
    }
}
