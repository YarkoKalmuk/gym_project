package com.epam.gym.dao;

import com.epam.gym.config.AppConfig;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DaoContextTest {
    @Test
    void daosUseTheirAssignedSingletonStorageBeans() {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var trainees = context.getBean(TraineeDao.class);
            var trainers = context.getBean(TrainerDao.class);
            var trainings = context.getBean(TrainingDao.class);
            var traineeStorage = context.getBean("traineeStorage", Map.class);
            var trainerStorage = context.getBean("trainerStorage", Map.class);
            var trainingStorage = context.getBean("trainingStorage", Map.class);

            var trainee = trainees.create(new Trainee());
            assertSame(trainee, traineeStorage.get(trainee.getUserId()));
            assertTrue(trainerStorage.isEmpty());
            assertTrue(trainingStorage.isEmpty());

            var trainer = trainers.create(new Trainer());
            var training = trainings.create(new Training());
            assertSame(trainer, trainerStorage.get(trainer.getUserId()));
            assertSame(training, trainingStorage.get(training.getId()));
            assertEquals(1, traineeStorage.size());
            assertEquals(1, trainerStorage.size());
            assertEquals(1, trainingStorage.size());
            assertSame(trainees, context.getBean(TraineeDao.class));
        }
    }
}
