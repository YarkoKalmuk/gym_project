package com.epam.gym.repository.impl;

import com.epam.gym.repository.TrainingTypeRepository;

import com.epam.gym.entity.TrainingType;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Repository;

import java.util.Locale;
import java.util.List;

@Repository
public class JpaTrainingTypeRepository implements TrainingTypeRepository {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<TrainingType> findAll() {
        return entityManager.createQuery("from TrainingType t order by t.name", TrainingType.class)
                .getResultList();
    }

    @Override
    public TrainingType require(TrainingType type) {
        if (type == null || type.getName() == null || type.getName().isBlank()) {
            throw new IllegalArgumentException("Training type is required");
        }
        return entityManager.createQuery(
                        "from TrainingType t where lower(t.name) = :name", TrainingType.class)
                .setParameter("name", type.getName().strip().toLowerCase(Locale.ROOT))
                .getResultList().stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown training type"));
    }
}
