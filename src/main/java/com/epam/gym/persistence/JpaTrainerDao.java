package com.epam.gym.persistence;

import com.epam.gym.dao.TrainerDao;
import com.epam.gym.model.Trainer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class JpaTrainerDao implements TrainerDao {
    private final PasswordEncoder passwordEncoder;
    private final TrainingTypeLookup trainingTypes;

    @PersistenceContext
    private EntityManager entityManager;

    public JpaTrainerDao(PasswordEncoder passwordEncoder, TrainingTypeLookup trainingTypes) {
        this.passwordEncoder = passwordEncoder;
        this.trainingTypes = trainingTypes;
    }

    @Override
    @Transactional
    public Trainer create(Trainer trainer) {
        if (trainer == null || trainer.getUserId() != null) {
            throw new IllegalArgumentException("A new trainer must be non-null and have no ID");
        }
        var record = new TrainerRecord();
        record.specialization = trainingTypes.require(trainer.getSpecialization());
        record.initializeAccount(trainer, passwordEncoder);
        entityManager.persist(record);
        var created = record.toProfile();
        created.setPassword(trainer.getPassword());
        return created;
    }

    @Override
    public Optional<Trainer> findById(Long id) {
        return findRecord(id).map(TrainerRecord::toProfile);
    }

    @Override
    public List<Trainer> findAll() {
        return entityManager.createQuery(
                        "from TrainerRecord t join fetch t.account join fetch t.specialization order by t.id",
                        TrainerRecord.class)
                .getResultList().stream().map(TrainerRecord::toProfile).toList();
    }

    @Override
    @Transactional
    public Trainer update(Trainer trainer) {
        Long id = trainer.getUserId();
        var record = findRecord(id).orElseThrow(() -> new NoSuchElementException("Trainer not found: " + id));
        record.specialization = trainingTypes.require(trainer.getSpecialization());
        record.updateAccount(trainer);
        return record.toProfile();
    }

    private Optional<TrainerRecord> findRecord(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Trainer ID must be positive");
        }
        return Optional.ofNullable(entityManager.find(TrainerRecord.class, id));
    }
}
