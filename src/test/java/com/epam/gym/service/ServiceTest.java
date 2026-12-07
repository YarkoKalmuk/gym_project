package com.epam.gym.service;

import com.epam.gym.dao.impl.InMemoryTraineeDao;
import com.epam.gym.dao.impl.InMemoryTrainerDao;
import com.epam.gym.dao.impl.InMemoryTrainingDao;
import com.epam.gym.entity.*;
import com.epam.gym.repository.Role;
import com.epam.gym.repository.UsernameLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class ServiceTest {
    private TraineeService trainees;
    private TrainerService trainers;
    private TrainingService trainings;

    @BeforeEach
    void setUp() {
        var traineeDao = new InMemoryTraineeDao(new HashMap<>());
        var trainerDao = new InMemoryTrainerDao(new HashMap<>());
        var credentials = new CredentialGenerator(new UsernameLookup() {
            @Override
            public boolean exists(String username) {
                return traineeDao.findAll().stream().anyMatch(profile -> username.equals(profile.getUsername()))
                        || trainerDao.findAll().stream().anyMatch(profile -> username.equals(profile.getUsername()));
            }

            @Override
            public boolean existsInRole(String username, Role role) {
                return (role == Role.TRAINEE ? traineeDao.findAll() : trainerDao.findAll()).stream()
                        .anyMatch(profile -> username.equalsIgnoreCase(profile.getUsername()));
            }
        });
        trainees = new TraineeService(traineeDao, credentials, null, trainerDao);
        trainers = new TrainerService(trainerDao, credentials, null);
        trainings = new TrainingService(new InMemoryTrainingDao(new HashMap<>()), null, traineeDao, trainerDao);
    }

    private Trainee trainee() {
        var profile = new Trainee();
        profile.setFirstName("John");
        profile.setLastName("Smith");
        return profile;
    }

    private TrainingType type() {
        var type = new TrainingType();
        type.setName("Fitness");
        return type;
    }

    private Trainer trainer() {
        var profile = new Trainer();
        profile.setFirstName("John");
        profile.setLastName("Smith");
        profile.setSpecialization(type());
        return profile;
    }

    private Training training(Long traineeId, Long trainerId) {
        var training = new Training();
        training.setTraineeId(traineeId);
        training.setTrainerId(trainerId);
        training.setName("Morning workout");
        training.setType(type());
        training.setDate(LocalDate.of(2026, 1, 15));
        training.setDurationMinutes(60);
        return training;
    }

    @Test
    void generatesUniqueUsernamesWithinRoleAndPreventsCrossRoleRegistration() {
        assertEquals("John.Smith", trainees.create(trainee()).getUsername());
        assertThrows(IllegalArgumentException.class, () -> trainers.create(trainer()));
        assertEquals("John.Smith1", trainees.create(trainee()).getUsername());
        var otherTrainer = trainer();
        otherTrainer.setFirstName("Jane");
        assertEquals("Jane.Smith", trainers.create(otherTrainer).getUsername());
    }

    @Test
    void passwordsFollowLengthAndCharacterRulesAndReplaceCallerCredentials() {
        for (int i = 0; i < 20; i++) {
            var profile = trainee();
            profile.setUsername("supplied");
            profile.setPassword("supplied");
            var created = trainees.create(profile);
            assertTrue(created.getPassword().matches("[A-Za-z0-9]{10}"));
            assertNotEquals("supplied", created.getUsername());
        }
        var trainer = trainer();
        trainer.setFirstName("Jane");
        assertTrue(trainers.create(trainer).getPassword().matches("[A-Za-z0-9]{10}"));
    }

    @Test
    void traineeUpdatePreservesCredentialsAndSupportsDeletion() {
        var original = trainees.create(trainee());
        var update = trainee();
        update.setUserId(original.getUserId());
        update.setFirstName("Jane");
        update.setPassword("replacement");
        update.setUsername("replacement");
        trainees.update(update);
        assertEquals(original.getUsername(), update.getUsername());
        assertEquals(original.getPassword(), update.getPassword());
        assertEquals("Jane", trainees.findById(update.getUserId()).getFirstName());
        assertEquals(1, trainees.findAll().size());
        trainees.deleteById(update.getUserId());
        assertTrue(trainees.findAll().isEmpty());
        assertThrows(NoSuchElementException.class, () -> trainees.findById(update.getUserId()));
        assertThrows(NoSuchElementException.class, () -> trainees.deleteById(update.getUserId()));
    }

    @Test
    void trainerUpdatePreservesCredentials() {
        var original = trainers.create(trainer());
        var update = trainer();
        update.setUserId(original.getUserId());
        update.setLastName("Jones");
        trainers.update(update);
        assertEquals(original.getUsername(), update.getUsername());
        assertEquals(original.getPassword(), update.getPassword());
        assertEquals("Jones", trainers.findById(update.getUserId()).getLastName());
        assertEquals(1, trainers.findAll().size());
    }

    @Test
    void keepsBasicCreationAndMissingRecordChecks() {
        assertThrows(IllegalArgumentException.class, () -> trainees.create(null));
        var blank = trainee();
        blank.setFirstName(" ");
        assertThrows(IllegalArgumentException.class, () -> trainees.create(blank));
        var missing = trainee();
        missing.setUserId(100L);
        assertThrows(NoSuchElementException.class, () -> trainees.update(missing));
        assertThrows(IllegalArgumentException.class, () -> trainees.create(missing));
        var missingTrainer = trainer();
        missingTrainer.setUserId(100L);
        assertThrows(NoSuchElementException.class, () -> trainers.update(missingTrainer));
        assertTrue(trainees.findAll().isEmpty());
        assertTrue(trainers.findAll().isEmpty());
    }

    @Test
    void creatingAnExistingProfileDoesNotChangeStoredCredentials() {
        var existing = trainees.create(trainee());
        String username = existing.getUsername();
        String password = existing.getPassword();
        assertThrows(IllegalArgumentException.class, () -> trainees.create(existing));
        assertEquals(username, existing.getUsername());
        assertEquals(password, existing.getPassword());
    }

    @Test
    void createsAndSelectsTrainingWithExistingParticipants() {
        var trainee = trainees.create(trainee());
        var trainerProfile = trainer();
        trainerProfile.setFirstName("Taylor");
        var trainer = trainers.create(trainerProfile);
        var created = trainings.create(training(trainee.getUserId(), trainer.getUserId()));
        assertSame(created, trainings.findById(created.getId()));
        assertEquals(1, trainings.findAll().size());
        assertThrows(NoSuchElementException.class, () -> trainings.findById(999L));
    }

    @Test
    void permitsProfileAndTrainingDataWithoutExtraBusinessValidation() {
        var future = trainee();
        future.setDateOfBirth(LocalDate.of(2026, 1, 15).plusDays(1));
        assertNotNull(trainees.create(future).getUserId());
        var trainer = trainer();
        trainer.setFirstName("Taylor");
        trainer.setSpecialization(null);
        assertNotNull(trainers.create(trainer).getUserId());
        var training = new Training();
        training.setTraineeId(999L);
        training.setTrainerId(999L);
        var created = trainings.create(training);
        assertSame(created, trainings.findById(created.getId()));
        assertThrows(IllegalArgumentException.class, () -> trainings.create(null));
    }

    @Test
    void rejectsTrainerCreationWithoutChangingExistingCredentials() {
        assertThrows(IllegalArgumentException.class, () -> trainers.create(null));
        var original = trainers.create(trainer());
        String username = original.getUsername();
        String password = original.getPassword();
        assertThrows(IllegalArgumentException.class, () -> trainers.create(original));
        assertEquals(username, original.getUsername());
        assertEquals(password, original.getPassword());
        assertEquals(1, trainers.findAll().size());
    }
}
