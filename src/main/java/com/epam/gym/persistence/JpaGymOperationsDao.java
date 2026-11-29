package com.epam.gym.persistence;

import com.epam.gym.dao.GymOperationsDao;
import com.epam.gym.dao.UsernameLookup;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.TrainingView;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class JpaGymOperationsDao implements GymOperationsDao, UsernameLookup {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public boolean exists(String username) {
        return !entityManager.createQuery("select u.id from UserAccount u where u.username = :username", Long.class)
                .setParameter("username", username)
                .getResultList().isEmpty();
    }

    @Override
    public Optional<String> findPasswordHash(String username, Role role) {
        String entity = role == Role.TRAINEE ? "TraineeRecord" : "TrainerRecord";
        return entityManager.createQuery(
                        "select p.account.passwordHash from " + entity + " p where p.account.username = :username",
                        String.class)
                .setParameter("username", username)
                .getResultList().stream().findFirst();
    }

    @Override
    public boolean replacePassword(String username, String currentHash, String newHash) {
        return entityManager.createQuery("""
                        update UserAccount u set u.passwordHash = :newHash
                        where u.username = :username and u.passwordHash = :currentHash
                        """)
                .setParameter("username", username)
                .setParameter("currentHash", currentHash)
                .setParameter("newHash", newHash)
                .executeUpdate() == 1;
    }

    @Override
    public ProfileView<Trainee, Trainer> traineeProfile(String username) {
        var trainee = requireProfile(TraineeRecord.class, username);
        return new ProfileView<>(trainee.toProfile(), assignedTrainers(trainee.id));
    }

    @Override
    public ProfileView<Trainer, Trainee> trainerProfile(String username) {
        var trainer = requireProfile(TrainerRecord.class, username);
        var trainees = entityManager.createQuery("""
                        select p from TrainerAssignment a join a.trainee p join fetch p.account
                        where a.trainer.id = :trainer order by p.account.username
                        """, TraineeRecord.class)
                .setParameter("trainer", trainer.id)
                .getResultList().stream().map(TraineeRecord::toProfile).toList();
        return new ProfileView<>(trainer.toProfile(), trainees);
    }

    @Override
    public void changeActiveState(String username, boolean active) {
        int updated = entityManager.createQuery("""
                        update UserAccount u set u.active = :active
                        where u.username = :username and u.active <> :active
                        """)
                .setParameter("active", active)
                .setParameter("username", username)
                .executeUpdate();
        if (updated == 0) {
            throw new IllegalStateException("Profile already has the requested active state");
        }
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
                from TrainingRecord t join t.trainee.account trainee join t.trainer.account trainer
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

    @Override
    public List<Trainer> unassignedTrainers(String traineeUsername) {
        var trainee = requireProfile(TraineeRecord.class, traineeUsername);
        return entityManager.createQuery("""
                        select t from TrainerRecord t join fetch t.account join fetch t.specialization
                        where t.account.active = true and not exists (
                            select a.id from TrainerAssignment a where a.trainee.id = :trainee and a.trainer = t)
                        order by t.account.username
                        """, TrainerRecord.class)
                .setParameter("trainee", trainee.id)
                .getResultList().stream().map(TrainerRecord::toProfile).toList();
    }

    @Override
    public List<Trainer> replaceTrainers(String traineeUsername, Set<String> trainerUsernames) {
        var trainee = requireProfile(TraineeRecord.class, traineeUsername);
        entityManager.lock(trainee, LockModeType.PESSIMISTIC_WRITE);
        var trainers = new ArrayList<TrainerRecord>();
        for (String username : trainerUsernames) {
            trainers.add(requireProfile(TrainerRecord.class, username));
        }

        var current = entityManager.createQuery("""
                        from TrainerAssignment a join fetch a.trainer where a.trainee.id = :trainee
                        """, TrainerAssignment.class)
                .setParameter("trainee", trainee.id)
                .getResultList();
        var requestedIds = trainers.stream().map(trainer -> trainer.id).collect(Collectors.toSet());
        var currentIds = current.stream().map(link -> link.trainer.id).collect(Collectors.toSet());
        for (var link : current) {
            if (!requestedIds.contains(link.trainer.id)) {
                entityManager.remove(link);
            }
        }
        for (var trainer : trainers) {
            if (!currentIds.contains(trainer.id)) {
                var link = new TrainerAssignment();
                link.trainee = trainee;
                link.trainer = trainer;
                entityManager.persist(link);
            }
        }
        return assignedTrainers(trainee.id);
    }

    private List<Trainer> assignedTrainers(Long traineeId) {
        return entityManager.createQuery("""
                        select t from TrainerAssignment a join a.trainer t
                        join fetch t.account join fetch t.specialization
                        where a.trainee.id = :trainee order by t.account.username
                        """, TrainerRecord.class)
                .setParameter("trainee", traineeId)
                .getResultList().stream().map(TrainerRecord::toProfile).toList();
    }

    private <T extends ProfileRecord> T requireProfile(Class<T> type, String username) {
        return entityManager.createQuery(
                        "from " + type.getSimpleName() + " p join fetch p.account where p.account.username = :username",
                        type)
                .setParameter("username", username)
                .getResultList().stream().findFirst()
                .orElseThrow(() -> new NoSuchElementException("Profile not found"));
    }
}
