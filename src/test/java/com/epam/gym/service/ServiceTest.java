package com.epam.gym.service;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.repository.TraineeRepository;
import com.epam.gym.repository.TrainerRepository;
import com.epam.gym.repository.TrainingRepository;
import com.epam.gym.repository.UsernameLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ServiceTest {
    private final TraineeRepository traineeRepository = mock(TraineeRepository.class);
    private final TrainerRepository trainerRepository = mock(TrainerRepository.class);
    private final TrainingRepository trainingRepository = mock(TrainingRepository.class);
    private final Set<String> usernames = new HashSet<>();
    private TraineeService trainees;
    private TrainerService trainers;
    private TrainingService trainings;

    @BeforeEach
    void setUp() {
        UsernameLookup usernameLookup = username -> usernames.contains(username);
        var credentials = new CredentialGenerator(usernameLookup);
        trainees = new TraineeService(traineeRepository, credentials, null, trainerRepository);
        trainers = new TrainerService(trainerRepository, credentials, null);
        trainings = new TrainingService(trainingRepository, null, traineeRepository, trainerRepository);

        when(traineeRepository.create(any())).thenAnswer(invocation -> {
            Trainee profile = invocation.getArgument(0);
            usernames.add(profile.getUsername());
            return profile;
        });
        when(trainerRepository.create(any())).thenAnswer(invocation -> {
            Trainer profile = invocation.getArgument(0);
            usernames.add(profile.getUsername());
            return profile;
        });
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

    @Test
    void generatesUniqueUsernamesAcrossBothProfileTypesAndReplacesSuppliedCredentials() {
        usernames.add("John.Smith");
        var trainee = trainee();
        trainee.setUsername("supplied");
        trainee.setPassword("supplied");
        var createdTrainee = trainees.create(trainee);
        var createdTrainer = trainers.create(trainer());

        assertEquals("John.Smith1", createdTrainee.getUsername());
        assertEquals("John.Smith2", createdTrainer.getUsername());
        assertTrue(createdTrainee.getPassword().matches("[A-Za-z0-9]{10}"));
        assertTrue(createdTrainer.getPassword().matches("[A-Za-z0-9]{10}"));
        verify(traineeRepository).create(trainee);
        verify(trainerRepository).create(createdTrainer);
    }

    @Test
    void rejectsInvalidNewProfilesBeforeRepositoryAccess() {
        assertThrows(IllegalArgumentException.class, () -> trainees.create(null));
        assertThrows(IllegalArgumentException.class, () -> trainers.create(null));
        var existingTrainee = trainee();
        existingTrainee.setUserId(1L);
        var existingTrainer = trainer();
        existingTrainer.setUserId(1L);
        assertThrows(IllegalArgumentException.class, () -> trainees.create(existingTrainee));
        assertThrows(IllegalArgumentException.class, () -> trainers.create(existingTrainer));
        verifyNoInteractions(traineeRepository, trainerRepository);
    }

    @Test
    void updatesPreserveStoredCredentialsAndDelegateChanges() {
        var storedTrainee = trainee();
        storedTrainee.setUserId(1L);
        storedTrainee.setUsername("john.smith");
        storedTrainee.setPassword("stored-trainee-password");
        when(traineeRepository.findById(1L)).thenReturn(Optional.of(storedTrainee));
        when(traineeRepository.update(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var traineeUpdate = trainee();
        traineeUpdate.setUserId(1L);
        traineeUpdate.setFirstName("Jane");
        traineeUpdate.setUsername("replacement");
        traineeUpdate.setPassword("replacement");

        var storedTrainer = trainer();
        storedTrainer.setUserId(2L);
        storedTrainer.setUsername("john.smith2");
        storedTrainer.setPassword("stored-trainer-password");
        when(trainerRepository.findById(2L)).thenReturn(Optional.of(storedTrainer));
        when(trainerRepository.update(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var trainerUpdate = trainer();
        trainerUpdate.setUserId(2L);
        trainerUpdate.setLastName("Jones");

        trainees.update(traineeUpdate);
        trainers.update(trainerUpdate);

        assertEquals("john.smith", traineeUpdate.getUsername());
        assertEquals("stored-trainee-password", traineeUpdate.getPassword());
        assertEquals("Jane", traineeUpdate.getFirstName());
        assertEquals("john.smith2", trainerUpdate.getUsername());
        assertEquals("stored-trainer-password", trainerUpdate.getPassword());
        assertEquals("Jones", trainerUpdate.getLastName());
        verify(traineeRepository).update(traineeUpdate);
        verify(trainerRepository).update(trainerUpdate);
    }

    @Test
    void profileLookupAndDeletionHandleMissingRecords() {
        when(traineeRepository.findById(7L)).thenReturn(Optional.empty());
        when(trainerRepository.findById(8L)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> trainees.findById(7L));
        assertThrows(NoSuchElementException.class, () -> trainers.findById(8L));
        var missingTrainee = trainee();
        missingTrainee.setUserId(7L);
        var missingTrainer = trainer();
        missingTrainer.setUserId(8L);
        assertThrows(NoSuchElementException.class, () -> trainees.update(missingTrainee));
        assertThrows(NoSuchElementException.class, () -> trainers.update(missingTrainer));
        trainees.deleteById(7L);

        verify(traineeRepository).deleteById(7L);
        verify(traineeRepository, times(2)).findById(7L);
        verify(trainerRepository, times(2)).findById(8L);
    }

    @Test
    void createsAndFindsTrainingThroughRepository() {
        var training = new Training();
        training.setTraineeId(10L);
        training.setTrainerId(20L);
        training.setName("Morning workout");
        training.setType(type());
        training.setDate(LocalDate.of(2026, 1, 15));
        training.setDurationMinutes(60);
        when(trainingRepository.create(training)).thenReturn(training);
        when(trainingRepository.findById(5L)).thenReturn(Optional.of(training));
        when(trainingRepository.findById(999L)).thenReturn(Optional.empty());
        when(trainingRepository.findAll()).thenReturn(List.of(training));

        assertSame(training, trainings.create(training));
        assertSame(training, trainings.findById(5L));
        assertEquals(List.of(training), trainings.findAll());
        assertThrows(NoSuchElementException.class, () -> trainings.findById(999L));
        verify(trainingRepository).create(training);
    }

    @Test
    void permitsProfileDataWithoutAdditionalServiceValidation() {
        var future = trainee();
        future.setDateOfBirth(LocalDate.of(2026, 1, 16));
        var trainer = trainer();
        trainer.setFirstName("Taylor");
        trainer.setSpecialization(null);

        assertSame(future, trainees.create(future));
        assertSame(trainer, trainers.create(trainer));
    }
}
