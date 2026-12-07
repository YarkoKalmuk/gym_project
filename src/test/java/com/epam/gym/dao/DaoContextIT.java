package com.epam.gym.dao;

import com.epam.gym.config.AppConfig;
import com.epam.gym.repository.TraineeRepository;
import com.epam.gym.repository.TrainerRepository;
import com.epam.gym.repository.TrainingRepository;
import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.entity.TrainingType;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DaoContextIT {
    @Test
    void traineeRemovalCascadesToOwnedRecordsAndPreservesSharedRecords() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var jdbc = new JdbcTemplate(context.getBean(DataSource.class));
            var trainee = register(gym, "Trainee");
            var otherTrainee = register(gym, "Other");
            var trainer = registerTrainer(gym, "Trainer");

            var deletedTraining = addTraining(gym, trainee, trainer);
            var retainedTraining = addTraining(gym, otherTrainee, trainer);
            jdbc.update("insert into trainee_trainer(trainee_id, trainer_id) values (?, ?)",
                    trainee.getUserId(), trainer.getUserId());
            jdbc.update("insert into trainee_trainer(trainee_id, trainer_id) values (?, ?)",
                    otherTrainee.getUserId(), trainer.getUserId());

            String hash = jdbc.queryForObject("select password_hash from users where username = ?",
                    String.class, trainee.getUsername());
            assertNotEquals(trainee.getPassword(), hash);
            assertTrue(context.getBean(PasswordEncoder.class).matches(trainee.getPassword(), hash));

            gym.deleteTraineeByUsername(credentials(trainee));

            assertFalse(gym.matchesTrainee(credentials(trainee)));

            assertTrue(context.getBean(TraineeRepository.class).findById(trainee.getUserId()).isEmpty());
            assertTrue(context.getBean(TrainingRepository.class).findById(deletedTraining.getId()).isEmpty());
            assertEquals(List.of(retainedTraining), context.getBean(TrainingRepository.class).findAll());
            assertEquals(List.of(otherTrainee), context.getBean(TraineeRepository.class).findAll());
            assertEquals(List.of(trainer), context.getBean(TrainerRepository.class).findAll());
            assertEquals(List.of(otherTrainee.getUserId()),
                    jdbc.queryForList("select trainee_id from trainee_trainer", Long.class));
            assertEquals(List.of(otherTrainee.getUsername(), trainer.getUsername()),
                    jdbc.queryForList("select username from users order by username", String.class));
            assertEquals(5, jdbc.queryForObject("select count(*) from training_type", Integer.class));
        }
    }

    @Test
    void rollsBackProfileAndAccountAfterFlushing() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var transactions = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));

            transactions.executeWithoutResult(status -> {
                register(gym, "RolledBack");
                flushAndClear(context);
                status.setRollbackOnly();
            });

            assertTrue(context.getBean(TraineeRepository.class).findAll().isEmpty());
            var jdbc = new JdbcTemplate(context.getBean(DataSource.class));
            assertEquals(0, jdbc.queryForObject("select count(*) from users", Integer.class));
        }
    }

    @Test
    void rollsBackCascadedDeletesAfterSqlExecution() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var jdbc = new JdbcTemplate(context.getBean(DataSource.class));
            var transactions = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            var trainee = register(gym, "Trainee");
            var trainer = registerTrainer(gym, "Trainer");
            var credentials = credentials(trainee);
            gym.replaceTraineeTrainers(credentials, List.of(trainer.getUsername()));
            var training = addTraining(gym, trainee, trainer);

            assertThrows(AbortTransaction.class, () -> transactions.executeWithoutResult(status -> {
                gym.deleteTraineeByUsername(credentials);
                flushAndClear(context);
                assertEquals(0, jdbc.queryForObject("select count(*) from trainee", Integer.class));
                assertEquals(0, jdbc.queryForObject("select count(*) from trainee_trainer", Integer.class));
                assertEquals(0, jdbc.queryForObject("select count(*) from training", Integer.class));
                assertEquals(1, jdbc.queryForObject("select count(*) from users", Integer.class));
                throw new AbortTransaction();
            }));

            assertTrue(gym.matchesTrainee(credentials));
            assertEquals(List.of(trainer), gym.findTraineeByUsername(credentials).assignments());
            assertEquals(List.of(training), context.getBean(TrainingRepository.class).findAll());
        }
    }

    @Test
    void rollsBackReplacedAssignmentsAfterSqlExecution() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var jdbc = new JdbcTemplate(context.getBean(DataSource.class));
            var transactions = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            var trainee = register(gym, "Trainee");
            var original = registerTrainer(gym, "Original");
            var replacement = registerTrainer(gym, "Replacement");
            var credentials = credentials(trainee);
            gym.replaceTraineeTrainers(credentials, List.of(original.getUsername()));

            assertThrows(AbortTransaction.class, () -> transactions.executeWithoutResult(status -> {
                gym.replaceTraineeTrainers(credentials, List.of(replacement.getUsername()));
                flushAndClear(context);
                assertEquals(List.of(replacement.getUserId()),
                        jdbc.queryForList("select trainer_id from trainee_trainer", Long.class));
                throw new AbortTransaction();
            }));

            assertEquals(List.of(original), gym.findTraineeByUsername(credentials).assignments());
        }
    }

    @Test
    void enforcesAssignmentUniquenessAndForeignKeys() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var jdbc = new JdbcTemplate(context.getBean(DataSource.class));
            var trainee = register(gym, "Trainee");
            var trainer = registerTrainer(gym, "Trainer");
            gym.replaceTraineeTrainers(credentials(trainee), List.of(trainer.getUsername()));

            String insert = "insert into trainee_trainer(trainee_id, trainer_id) values (?, ?)";
            assertThrows(DataIntegrityViolationException.class,
                    () -> jdbc.update(insert, trainee.getUserId(), trainer.getUserId()));
            assertThrows(DataIntegrityViolationException.class,
                    () -> jdbc.update(insert, trainee.getUserId(), Long.MAX_VALUE));
            assertThrows(DataIntegrityViolationException.class,
                    () -> jdbc.update(insert, Long.MAX_VALUE, trainer.getUserId()));

            assertEquals(List.of(trainer), gym.findTraineeByUsername(credentials(trainee)).assignments());
        }
    }

    @Test
    void profileUpdatePreservesPasswordChangedAfterProfileWasLoaded() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var trainee = register(gym, "Trainee");
            var credentials = credentials(trainee);
            var manager = context.getBean(PlatformTransactionManager.class);
            var transactions = new TransactionTemplate(manager);
            var concurrentWrite = new TransactionTemplate(manager);
            concurrentWrite.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

            transactions.executeWithoutResult(status -> {
                var dao = context.getBean(TraineeRepository.class);
                var loaded = dao.findById(trainee.getUserId()).orElseThrow();
                concurrentWrite.executeWithoutResult(inner -> gym.changeTraineePassword(credentials, "new password"));
                loaded.setFirstName("Updated");
                dao.update(loaded);
                flushAndClear(context);
            });

            var updatedCredentials = new Credentials(credentials.username(), "new password");
            assertFalse(gym.matchesTrainee(credentials));
            assertEquals("Updated", gym.findTraineeByUsername(updatedCredentials).profile().getFirstName());
        }
    }

    @Test
    void readsUpdatedActiveStateAfterLoadingProfileInSameTransaction() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var credentials = credentials(register(gym, "Trainee"));
            var transactions = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));

            transactions.executeWithoutResult(status -> {
                assertFalse(gym.findTraineeByUsername(credentials).profile().isActive());
                gym.setTraineeActive(credentials, true);
                assertTrue(gym.findTraineeByUsername(credentials).profile().isActive());
            });

            assertTrue(gym.findTraineeByUsername(credentials).profile().isActive());
        }
    }

    @Test
    void duplicateUsernameLogsOnlySqlStatus() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var existing = register(gym, "Private");
            var duplicate = new Trainee();
            duplicate.setFirstName("Other");
            duplicate.setLastName("Example");
            duplicate.setUsername(existing.getUsername());
            duplicate.setPassword("secret");

            var messages = new ArrayList<LogRecord>();
            var logger = Logger.getLogger("org.hibernate.engine.jdbc.spi.SqlExceptionHelper");
            var handler = new Handler() {
                @Override
                public void publish(LogRecord record) {
                    messages.add(record);
                }

                @Override
                public void flush() {
                }

                @Override
                public void close() {
                }
            };
            logger.addHandler(handler);
            try {
                var dao = context.getBean(TraineeRepository.class);
                assertThrows(RuntimeException.class, () -> dao.create(duplicate));
            } finally {
                logger.removeHandler(handler);
            }

            assertEquals(List.of("SQL Error: 23505, SQLState: 23505"),
                    messages.stream().map(LogRecord::getMessage).toList());
            assertNull(messages.getFirst().getThrown());
        }
    }

    private static void flushAndClear(AnnotationConfigApplicationContext context) {
        var factory = context.getBean(EntityManagerFactory.class);
        var entityManager = EntityManagerFactoryUtils.getTransactionalEntityManager(factory);
        assertNotNull(entityManager);
        entityManager.flush();
        entityManager.clear();
    }

    private static final class AbortTransaction extends RuntimeException {
    }

    private static Trainer registerTrainer(GymFacade gym, String firstName) {
        var trainer = new Trainer();
        trainer.setFirstName(firstName);
        trainer.setLastName("Example");
        var type = new TrainingType();
        type.setName("yoga");
        trainer.setSpecialization(type);
        return gym.createTrainer(trainer);
    }

    private static Trainee register(GymFacade gym, String firstName) {
        var trainee = new Trainee();
        trainee.setFirstName(firstName);
        trainee.setLastName("Example");
        return gym.createTrainee(trainee);
    }

    private static Credentials credentials(Trainee trainee) {
        return new Credentials(trainee.getUsername(), trainee.getPassword());
    }

    private static Training addTraining(GymFacade gym, Trainee trainee, Trainer trainer) {
        return gym.addTraining(credentials(trainee), trainee.getUsername(), trainer.getUsername(),
                "Yoga session", LocalDate.of(2026, 1, 15), "yoga", 30);
    }
}
