package com.epam.gym.dao;

import com.epam.gym.config.AppConfig;
import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.model.TrainingType;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DaoContextTest {
    @Test
    void traineeRemovalCascadesToOwnedRecordsAndPreservesSharedRecords() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var jdbc = new JdbcTemplate(context.getBean(DataSource.class));
            var trainee = register(gym, "Trainee");
            var otherTrainee = register(gym, "Other");
            var trainer = new Trainer();
            trainer.setFirstName("Trainer");
            trainer.setLastName("Example");
            var type = new TrainingType();
            type.setName("yoga");
            trainer.setSpecialization(type);
            trainer = gym.createTrainer(trainer);

            var deletedTraining = gym.createTraining(training(trainee, trainer, type));
            var retainedTraining = gym.createTraining(training(otherTrainee, trainer, type));
            jdbc.update("insert into trainee_trainer(trainee_id, trainer_id) values (?, ?)",
                    trainee.getUserId(), trainer.getUserId());
            jdbc.update("insert into trainee_trainer(trainee_id, trainer_id) values (?, ?)",
                    otherTrainee.getUserId(), trainer.getUserId());

            String hash = jdbc.queryForObject("select password_hash from users where username = ?",
                    String.class, trainee.getUsername());
            assertNotEquals(trainee.getPassword(), hash);
            assertTrue(context.getBean(PasswordEncoder.class).matches(trainee.getPassword(), hash));

            gym.deleteTraineeById(trainee.getUserId());

            assertTrue(context.getBean(TraineeDao.class).findById(trainee.getUserId()).isEmpty());
            assertTrue(context.getBean(TrainingDao.class).findById(deletedTraining.getId()).isEmpty());
            assertEquals(List.of(retainedTraining), gym.findAllTrainings());
            assertEquals(List.of(otherTrainee), gym.findAllTrainees());
            assertEquals(List.of(trainer), gym.findAllTrainers());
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
                var factory = context.getBean(EntityManagerFactory.class);
                var entityManager = org.springframework.orm.jpa.EntityManagerFactoryUtils
                        .getTransactionalEntityManager(factory);
                assertNotNull(entityManager);
                entityManager.flush();
                status.setRollbackOnly();
            });

            assertTrue(gym.findAllTrainees().isEmpty());
            var jdbc = new JdbcTemplate(context.getBean(DataSource.class));
            assertEquals(0, jdbc.queryForObject("select count(*) from users", Integer.class));
        }
    }

    private static Trainee register(GymFacade gym, String firstName) {
        var trainee = new Trainee();
        trainee.setFirstName(firstName);
        trainee.setLastName("Example");
        return gym.createTrainee(trainee);
    }

    private static Training training(Trainee trainee, Trainer trainer, TrainingType type) {
        var training = new Training();
        training.setTraineeId(trainee.getUserId());
        training.setTrainerId(trainer.getUserId());
        training.setType(type);
        training.setName("Yoga session");
        training.setDate(LocalDate.of(2026, 1, 15));
        training.setDurationMinutes(30);
        return training;
    }
}
