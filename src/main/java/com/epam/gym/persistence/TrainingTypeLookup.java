package com.epam.gym.persistence;

import com.epam.gym.model.TrainingType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
class TrainingTypeLookup {
    @PersistenceContext
    private EntityManager entityManager;

    TrainingTypeRecord require(TrainingType type) {
        if (type == null || type.getName() == null || type.getName().isBlank()) {
            throw new IllegalArgumentException("Training type is required");
        }
        return entityManager.createQuery(
                        "from TrainingTypeRecord t where lower(t.name) = :name", TrainingTypeRecord.class)
                .setParameter("name", type.getName().strip().toLowerCase(Locale.ROOT))
                .getResultList().stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown training type"));
    }
}
