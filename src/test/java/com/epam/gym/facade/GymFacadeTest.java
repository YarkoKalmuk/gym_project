package com.epam.gym.facade;

import com.epam.gym.config.AppConfig;
import com.epam.gym.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.LocalDate;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class GymFacadeTest {
    @Test
    void exposesProfileAndTrainingLifecycleThroughSpringWiring() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            var trainee = new Trainee();
            trainee.setFirstName("John");
            trainee.setLastName("Smith");
            gym.createTrainee(trainee);
            var trainer = new Trainer();
            trainer.setFirstName("John");
            trainer.setLastName("Smith");
            gym.createTrainer(trainer);
            assertEquals("John.Smith", trainee.getUsername());
            assertEquals("John.Smith1", trainer.getUsername());
            assertEquals(10, trainer.getPassword().length());

            var update = new Trainee();
            update.setUserId(trainee.getUserId());
            update.setAddress("Updated address");
            assertSame(update, gym.updateTrainee(update));
            assertEquals("Updated address", gym.findTraineeById(trainee.getUserId()).getAddress());
            assertEquals(trainee.getPassword(), update.getPassword());

            var type = new TrainingType();
            type.setName("Yoga");
            var trainerUpdate = new Trainer();
            trainerUpdate.setUserId(trainer.getUserId());
            trainerUpdate.setSpecialization(type);
            gym.updateTrainer(trainerUpdate);
            assertSame(type, gym.findTrainerById(trainer.getUserId()).getSpecialization());
            assertEquals(trainer.getUsername(), trainerUpdate.getUsername());

            var training = new Training();
            training.setTraineeId(trainee.getUserId());
            training.setTrainerId(trainer.getUserId());
            training.setName("Yoga session");
            training.setDate(LocalDate.now());
            training.setType(type);
            training.setDurationMinutes(30);
            assertSame(training, gym.createTraining(training));
            assertSame(training, gym.findTrainingById(training.getId()));
            assertEquals(1, gym.findAllTrainees().size());
            assertEquals(1, gym.findAllTrainers().size());
            assertEquals(1, gym.findAllTrainings().size());
            gym.deleteTraineeById(trainee.getUserId());
            assertTrue(gym.findAllTrainees().isEmpty());
            assertThrows(NoSuchElementException.class, () -> gym.findTraineeById(trainee.getUserId()));
        }
    }

    @Test
    void propagatesServiceErrors() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            assertThrows(IllegalArgumentException.class, () -> gym.createTrainee(new Trainee()));
            assertThrows(NoSuchElementException.class, () -> gym.findTrainerById(99L));
            assertThrows(NoSuchElementException.class, () -> gym.findTrainingById(99L));
            assertThrows(NoSuchElementException.class, () -> gym.deleteTraineeById(99L));
        }
    }
}
