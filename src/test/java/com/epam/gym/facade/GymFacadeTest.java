package com.epam.gym.facade;

import com.epam.gym.config.AppConfig;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.model.TrainingType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.LocalDate;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class GymFacadeTest {
    private AnnotationConfigApplicationContext context;
    private GymFacade gym;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(AppConfig.class);
        gym = context.getBean(GymFacade.class);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void createsTraineeWithGeneratedUsername() {
        var trainee = createTrainee();

        assertEquals("John.Smith", trainee.getUsername());
    }

    @Test
    void createsTrainerWithUniqueUsername() {
        createTrainee();

        var trainer = createTrainer();

        assertEquals("John.Smith1", trainer.getUsername());
    }

    @Test
    void createsTrainerWithGeneratedPassword() {
        var trainer = createTrainer();

        assertEquals(10, trainer.getPassword().length());
    }

    @Test
    void updatesTraineeAddressAndPreservesCredentials() {
        var trainee = createTrainee();
        var update = new Trainee();
        update.setUserId(trainee.getUserId());
        update.setAddress("Updated address");

        assertSame(update, gym.updateTrainee(update));

        var saved = gym.findTraineeById(trainee.getUserId());
        assertEquals("Updated address", saved.getAddress());
        assertEquals(trainee.getPassword(), saved.getPassword());
    }

    @Test
    void updatesTrainerSpecializationAndPreservesUsername() {
        var trainer = createTrainer();
        var type = new TrainingType();
        type.setName("Yoga");
        var update = new Trainer();
        update.setUserId(trainer.getUserId());
        update.setSpecialization(type);

        gym.updateTrainer(update);

        var saved = gym.findTrainerById(trainer.getUserId());
        assertSame(type, saved.getSpecialization());
        assertEquals(trainer.getUsername(), saved.getUsername());
    }

    @Test
    void createsTrainingWithExistingParticipants() {
        var trainee = createTrainee();
        var trainer = createTrainer();
        var type = new TrainingType();
        type.setName("Yoga");
        var training = new Training();
        training.setTraineeId(trainee.getUserId());
        training.setTrainerId(trainer.getUserId());
        training.setName("Yoga session");
        training.setDate(LocalDate.of(2026, 1, 15));
        training.setType(type);
        training.setDurationMinutes(30);

        assertSame(training, gym.createTraining(training));
        assertSame(training, gym.findTrainingById(training.getId()));
    }

    @Test
    void listsCreatedTrainee() {
        var trainee = createTrainee();

        var trainees = gym.findAllTrainees();
        assertEquals(1, trainees.size());
        assertSame(trainee, trainees.getFirst());
    }

    @Test
    void listsCreatedTrainer() {
        var trainer = createTrainer();

        var trainers = gym.findAllTrainers();
        assertEquals(1, trainers.size());
        assertSame(trainer, trainers.getFirst());
    }

    @Test
    void listsCreatedTraining() {
        var training = gym.createTraining(new Training());

        var trainings = gym.findAllTrainings();
        assertEquals(1, trainings.size());
        assertSame(training, trainings.getFirst());
    }

    @Test
    void deletesTrainee() {
        var trainee = createTrainee();

        gym.deleteTraineeById(trainee.getUserId());

        assertTrue(gym.findAllTrainees().isEmpty());
        assertThrows(NoSuchElementException.class, () -> gym.findTraineeById(trainee.getUserId()));
    }

    @Test
    void rejectsTraineeWithoutNames() {
        assertThrows(IllegalArgumentException.class, () -> gym.createTrainee(new Trainee()));
    }

    @Test
    void throwsWhenTrainerIsMissing() {
        assertThrows(NoSuchElementException.class, () -> gym.findTrainerById(99L));
    }

    @Test
    void throwsWhenTrainingIsMissing() {
        assertThrows(NoSuchElementException.class, () -> gym.findTrainingById(99L));
    }

    @Test
    void throwsWhenDeletingMissingTrainee() {
        assertThrows(NoSuchElementException.class, () -> gym.deleteTraineeById(99L));
    }

    private Trainee createTrainee() {
        var trainee = new Trainee();
        trainee.setFirstName("John");
        trainee.setLastName("Smith");
        return gym.createTrainee(trainee);
    }

    private Trainer createTrainer() {
        var trainer = new Trainer();
        trainer.setFirstName("John");
        trainer.setLastName("Smith");
        return gym.createTrainer(trainer);
    }
}
