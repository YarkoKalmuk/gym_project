package com.epam.gym.repository;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class JpaTraineeRepository implements TraineeRepository {
    private final PasswordEncoder passwordEncoder;

    @PersistenceContext
    private EntityManager entityManager;

    public JpaTraineeRepository(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public Trainee create(Trainee trainee) {
        if (trainee == null || trainee.getUserId() != null) {
            throw new IllegalArgumentException("A new trainee must be non-null and have no ID");
        }
        var record = new Trainee();
        record.initializeAccount(trainee, passwordEncoder.encode(trainee.getPassword()));
        record.updateAccount(trainee);
        record.setDateOfBirth(trainee.getDateOfBirth());
        record.setAddress(trainee.getAddress());
        entityManager.persist(record);
        var created = new Trainee();
        created.setUserId(record.getUserId());
        created.setUsername(record.getUsername());
        created.updateAccount(record);
        created.setAddress(record.getAddress());
        created.setDateOfBirth(record.getDateOfBirth());
        created.setPassword(trainee.getPassword());
        return created;
    }

    @Override
    public Optional<Trainee> findById(Long id) {
        return findRecord(id);
    }

    @Override
    public List<Trainee> findAll() {
        return entityManager.createQuery("from Trainee t join fetch t.account order by t.userId", Trainee.class)
                .getResultList();
    }

    @Override
    @Transactional
    public Trainee update(Trainee trainee) {
        var record = requireRecord(trainee.getUserId());
        record.updateAccount(trainee);
        record.setDateOfBirth(trainee.getDateOfBirth());
        record.setAddress(trainee.getAddress());
        return record;
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        entityManager.remove(requireRecord(id));
    }

    private Trainee requireRecord(Long id) {
        return findRecord(id).orElseThrow(() -> new NoSuchElementException("Trainee not found: " + id));
    }

    private Optional<Trainee> findRecord(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Trainee ID must be positive");
        }
        return Optional.ofNullable(entityManager.find(Trainee.class, id));
    }

    @Override
    public Trainee requireByUsername(String username) {
        return entityManager.createQuery("""
                        from Trainee p join fetch p.account where p.account.username = :username
                        """, Trainee.class)
                .setParameter("username", username)
                .getResultList().stream().findFirst()
                .orElseThrow(() -> new NoSuchElementException("Profile not found"));
    }

    @Override
    public List<Trainer> assignedTrainers(Long traineeId) {
        return entityManager.createQuery("""
                        select t from Trainee p join p.trainers t
                        join fetch t.account join fetch t.specialization
                        where p.userId = :trainee order by t.account.username
                        """, Trainer.class)
                .setParameter("trainee", traineeId)
                .getResultList();
    }

    @Override
    @Transactional
    public void replaceTrainers(Trainee trainee, List<Trainer> trainers) {
        entityManager.lock(trainee, LockModeType.PESSIMISTIC_WRITE);
        trainee.getTrainers().retainAll(trainers);
        trainee.getTrainers().addAll(trainers);
    }
}
