package com.epam.gym.persistence;

import com.epam.gym.dao.TraineeDao;
import com.epam.gym.model.Trainee;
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
public class JpaTraineeDao implements TraineeDao {
    private final PasswordEncoder passwordEncoder;

    @PersistenceContext
    private EntityManager entityManager;

    public JpaTraineeDao(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public Trainee create(Trainee trainee) {
        if (trainee == null || trainee.getUserId() != null) {
            throw new IllegalArgumentException("A new trainee must be non-null and have no ID");
        }
        var record = new TraineeRecord();
        record.initializeAccount(trainee, passwordEncoder);
        record.update(trainee);
        entityManager.persist(record);
        var created = record.toProfile();
        created.setPassword(trainee.getPassword());
        return created;
    }

    @Override
    public Optional<Trainee> findById(Long id) {
        return findRecord(id).map(TraineeRecord::toProfile);
    }

    @Override
    public List<Trainee> findAll() {
        return entityManager.createQuery("from TraineeRecord t join fetch t.account order by t.id", TraineeRecord.class)
                .getResultList().stream().map(TraineeRecord::toProfile).toList();
    }

    @Override
    @Transactional
    public Trainee update(Trainee trainee) {
        var record = requireRecord(trainee.getUserId());
        record.update(trainee);
        return record.toProfile();
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        entityManager.remove(requireRecord(id));
    }

    private TraineeRecord requireRecord(Long id) {
        return findRecord(id).orElseThrow(() -> new NoSuchElementException("Trainee not found: " + id));
    }

    private Optional<TraineeRecord> findRecord(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Trainee ID must be positive");
        }
        return Optional.ofNullable(entityManager.find(TraineeRecord.class, id));
    }
}
