package com.epam.gym.repository;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;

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
public class JpaTrainerRepository implements TrainerRepository {
    private final PasswordEncoder passwordEncoder;
    private final TrainingTypeRepository trainingTypes;

    @PersistenceContext
    private EntityManager entityManager;

    public JpaTrainerRepository(PasswordEncoder passwordEncoder, TrainingTypeRepository trainingTypes) {
        this.passwordEncoder = passwordEncoder;
        this.trainingTypes = trainingTypes;
    }

    @Override
    @Transactional
    public Trainer create(Trainer trainer) {
        if (trainer == null || trainer.getUserId() != null) {
            throw new IllegalArgumentException("A new trainer must be non-null and have no ID");
        }
        var record = new Trainer();
        record.setSpecialization(trainingTypes.require(trainer.getSpecialization()));
        record.initializeAccount(trainer, passwordEncoder.encode(trainer.getPassword()));
        entityManager.persist(record);
        var created = new Trainer();
        created.setUserId(record.getUserId());
        created.setUsername(record.getUsername());
        created.updateAccount(record);
        created.setSpecialization(record.getSpecialization());
        created.setPassword(trainer.getPassword());
        return created;
    }

    @Override
    public Optional<Trainer> findById(Long id) {
        return findRecord(id);
    }

    @Override
    public List<Trainer> findAll() {
        return entityManager.createQuery(
                        "from Trainer t join fetch t.account join fetch t.specialization order by t.userId",
                        Trainer.class)
                .getResultList();
    }

    @Override
    @Transactional
    public Trainer update(Trainer trainer) {
        Long id = trainer.getUserId();
        var record = findRecord(id).orElseThrow(() -> new NoSuchElementException("Trainer not found: " + id));
        record.setSpecialization(trainingTypes.require(trainer.getSpecialization()));
        record.updateAccount(trainer);
        return record;
    }

    private Optional<Trainer> findRecord(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Trainer ID must be positive");
        }
        return Optional.ofNullable(entityManager.find(Trainer.class, id));
    }

    @Override
    public Trainer requireByUsername(String username) {
        return entityManager.createQuery("""
                        from Trainer p join fetch p.account where p.account.username = :username
                        """, Trainer.class)
                .setParameter("username", username)
                .getResultList().stream().findFirst()
                .orElseThrow(() -> new NoSuchElementException("Profile not found"));
    }

    @Override
    public List<Trainee> assignedTrainees(Long trainerId) {
        return entityManager.createQuery("""
                        select p from Trainer t join t.trainees p join fetch p.account
                        where t.userId = :trainer order by p.account.username
                        """, Trainee.class)
                .setParameter("trainer", trainerId)
                .getResultList();
    }

    @Override
    public List<Trainer> unassignedTrainers(Long traineeId) {
        return entityManager.createQuery("""
                        select t from Trainer t join fetch t.account join fetch t.specialization
                        where t.account.active = true and not exists (
                            select p.userId from Trainee p where p.userId = :trainee and t member of p.trainers)
                        order by t.account.username
                        """, Trainer.class)
                .setParameter("trainee", traineeId)
                .getResultList();
    }
}
