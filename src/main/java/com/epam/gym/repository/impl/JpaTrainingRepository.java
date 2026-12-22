package com.epam.gym.repository.impl;

import com.epam.gym.model.Role;
import com.epam.gym.repository.TrainingRepository;
import com.epam.gym.repository.TrainingTypeRepository;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.model.TrainingView;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class JpaTrainingRepository implements TrainingRepository {
    private final TrainingTypeRepository trainingTypes;

    @PersistenceContext
    private EntityManager entityManager;

    public JpaTrainingRepository(TrainingTypeRepository trainingTypes) {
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
        var trainee = requireParticipant(Trainee.class, training.getTraineeId());
        var trainer = requireParticipant(Trainer.class, training.getTrainerId());
        var type = trainingTypes.require(training.getType());
        var created = new Training(training, trainee, trainer, type);
        entityManager.persist(created);
        return created;
    }

    @Override
    public Optional<Training> findById(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Training ID must be positive");
        }
        return Optional.ofNullable(entityManager.find(Training.class, id));
    }

    @Override
    public List<Training> findAll() {
        return entityManager.createQuery("""
                        from Training t join fetch t.trainee join fetch t.trainer join fetch t.type order by t.id
                        """, Training.class)
                .getResultList();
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

    @Override
    public List<TrainingView> trainings(String username, Role role, LocalDate from, LocalDate to,
                                        String counterpartName, String type) {
        String owner = role == Role.TRAINEE ? "trainee" : "trainer";
        String counterpart = role == Role.TRAINEE ? "trainer" : "trainee";
        var hql = new StringBuilder("""
                select new com.epam.gym.model.TrainingView(
                    t.id, t.name, t.type.name, t.date, t.durationMinutes,
                    concat(trainee.firstName, ' ', trainee.lastName), concat(trainer.firstName, ' ', trainer.lastName))
                from Training t join t.trainee trainee join t.trainer trainer
                """);
        hql.append(" where ").append(owner).append(".username = :username");
        var parameters = new HashMap<String, Object>();
        parameters.put("username", username);
        if (from != null) {
            hql.append(" and t.date >= :fromDate");
            parameters.put("fromDate", from);
        }
        if (to != null) {
            hql.append(" and t.date <= :toDate");
            parameters.put("toDate", to);
        }
        if (counterpartName != null) {
            hql.append(" and locate(:name, lower(concat(").append(counterpart).append(".firstName, ' ', ")
                    .append(counterpart).append(".lastName))) > 0");
            parameters.put("name", counterpartName.toLowerCase(Locale.ROOT));
        }
        if (type != null) {
            hql.append(" and lower(t.type.name) = :type");
            parameters.put("type", type.toLowerCase(Locale.ROOT));
        }
        hql.append(" order by t.date, t.id");
        var query = entityManager.createQuery(hql.toString(), TrainingView.class);
        parameters.forEach(query::setParameter);
        return List.copyOf(query.getResultList());
    }
}
