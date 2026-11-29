package com.epam.gym.persistence;

import com.epam.gym.dao.TrainingDao;
import com.epam.gym.model.Training;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class JpaTrainingDao implements TrainingDao {
    private final TrainingTypeLookup trainingTypes;

    @PersistenceContext
    private EntityManager entityManager;

    public JpaTrainingDao(TrainingTypeLookup trainingTypes) {
        this.trainingTypes = trainingTypes;
    }

    @Override
    @Transactional
    public Training create(Training training) {
        if (training == null || training.getId() != null) {
            throw new IllegalArgumentException("A new training must be non-null and have no ID");
        }
        if (training.getName() == null || training.getName().isBlank()
                || training.getDate() == null || training.getDurationMinutes() <= 0) {
            throw new IllegalArgumentException("Training requires a name, date and positive duration");
        }
        var record = new TrainingRecord();
        record.trainee = requireParticipant(TraineeRecord.class, training.getTraineeId());
        record.trainer = requireParticipant(TrainerRecord.class, training.getTrainerId());
        record.type = trainingTypes.require(training.getType());
        record.name = training.getName();
        record.date = training.getDate();
        record.durationMinutes = training.getDurationMinutes();
        entityManager.persist(record);
        return record.toTraining();
    }

    @Override
    public Optional<Training> findById(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Training ID must be positive");
        }
        return Optional.ofNullable(entityManager.find(TrainingRecord.class, id)).map(TrainingRecord::toTraining);
    }

    @Override
    public List<Training> findAll() {
        return entityManager.createQuery("""
                        from TrainingRecord t join fetch t.trainee join fetch t.trainer join fetch t.type order by t.id
                        """, TrainingRecord.class)
                .getResultList().stream().map(TrainingRecord::toTraining).toList();
    }

    private <T> T requireParticipant(Class<T> type, Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Training participant IDs must be positive");
        }
        var participant = entityManager.find(type, id);
        if (participant == null) {
            throw new NoSuchElementException("Training participant not found: " + id);
        }
        return participant;
    }
}
