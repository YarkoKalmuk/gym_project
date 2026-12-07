package com.epam.gym.storage;

import com.epam.gym.config.InMemoryTestConfig;
import com.epam.gym.repository.TraineeRepository;
import com.epam.gym.repository.TrainerRepository;
import com.epam.gym.repository.TrainingRepository;
import com.epam.gym.entity.Trainee;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StorageInitializerIT {
    @TempDir
    Path directory;

    @Test
    void loadsSingleSeedFileThroughExternalPropertiesAndPreservesMapIdentity() throws Exception {
        Path properties = directory.resolve("application.properties");
        Files.writeString(properties, """
                storage.data.path=classpath:data/gym.csv
                """);
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("externalConfig", Map.of("gym.config", properties.toUri().toString())));
            context.register(InMemoryTestConfig.class);
            context.refresh();
            var trainees = context.getBean(TraineeRepository.class);
            var trainers = context.getBean(TrainerRepository.class);
            var trainings = context.getBean(TrainingRepository.class);
            var trainee = trainees.findById(1L).orElseThrow();
            assertEquals("Emma", trainee.getFirstName());
            assertEquals("2000-05-12", trainee.getDateOfBirth().toString());
            assertTrue(trainee.isActive());
            assertEquals("Fitness", trainers.findById(1L).orElseThrow().getSpecialization().getName());
            var training = trainings.findById(1L).orElseThrow();
            assertEquals(trainee.getUserId(), training.getTraineeId());
            assertEquals(60, training.getDurationMinutes());
            var created = trainees.create(new Trainee());
            assertEquals(2L, created.getUserId());
            assertSame(created, context.getBean("traineeStorage", Map.class).get(2L));
            trainees.deleteById(1L);
            assertTrue(context.getBean(TraineeRepository.class).findById(1L).isEmpty());
            assertEquals(1, trainees.findAll().size());
        }
    }

}
