package com.epam.gym.dao.impl;

import com.epam.gym.repository.TrainingRepository;
import com.epam.gym.entity.Training;
import com.epam.gym.model.TrainingView;
import com.epam.gym.repository.Role;

import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Qualifier;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryTrainingDao implements TrainingRepository {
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

    @Override
    public List<TrainingView> trainings(String username, Role role, LocalDate from, LocalDate to,
                                        String counterpartName, String type) {
        throw new UnsupportedOperationException("Training history requires the Hibernate repository");
    }
}
