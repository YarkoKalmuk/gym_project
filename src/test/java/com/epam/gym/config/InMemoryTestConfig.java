package com.epam.gym.config;

import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.storage.StorageInitializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import com.epam.gym.dao.impl.InMemoryTraineeDao;
import com.epam.gym.dao.impl.InMemoryTrainerDao;
import com.epam.gym.dao.impl.InMemoryTrainingDao;
import com.epam.gym.service.CredentialGenerator;
import com.epam.gym.service.TraineeService;
import com.epam.gym.service.TrainerService;
import com.epam.gym.service.TrainingService;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@PropertySource("${gym.config:classpath:application.properties}")
@Configuration
@Import({InMemoryTraineeDao.class, InMemoryTrainerDao.class, InMemoryTrainingDao.class,
        CredentialGenerator.class, TraineeService.class, TrainerService.class, TrainingService.class})
public class InMemoryTestConfig {

    @Bean
    public static PropertySourcesPlaceholderConfigurer propertyPlaceholders() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    public static StorageInitializer storageInitializer(@Value("${storage.data.path}") String path) {
        return new StorageInitializer(path);
    }

    @Bean
    public Map<Long, Trainee> traineeStorage() {
        return new HashMap<>();
    }

    @Bean
    public Map<Long, Trainer> trainerStorage() {
        return new HashMap<>();
    }

    @Bean
    public Map<Long, Training> trainingStorage() {
        return new HashMap<>();
    }
}
