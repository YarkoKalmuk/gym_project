package com.epam.gym.service;

import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GymRegistrationTest {
    private final TraineeService trainees = mock(TraineeService.class);
    private final TrainerService trainers = mock(TrainerService.class);
    private final GymRegistration registration = new GymRegistration(trainees, trainers);

    @Test
    void retriesUniqueViolationOutsideAnExistingTransaction() {
        var trainee = new Trainee();
        when(trainees.create(trainee)).thenThrow(uniqueViolation()).thenReturn(trainee);
        assertSame(trainee, registration.createTrainee(trainee));
        verify(trainees, times(2)).create(trainee);
    }

    @Test
    void boundsRetriesAndOmitsDatabaseDetailsFromFinalError() {
        var trainer = new Trainer();
        when(trainers.create(trainer)).thenThrow(uniqueViolation());
        var failure = assertThrows(IllegalStateException.class, () -> registration.createTrainer(trainer));
        assertEquals("Could not allocate a unique username", failure.getMessage());
        assertNull(failure.getCause());
        verify(trainers, times(3)).create(trainer);
    }

    @Test
    void propagatesValidationErrorsWithoutRetry() {
        var trainer = new Trainer();
        var failure = new IllegalArgumentException("Missing specialization");
        when(trainers.create(trainer)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalArgumentException.class, () -> registration.createTrainer(trainer)));
        verify(trainers).create(trainer);
    }

    @Test
    void leavesExistingTransactionInControlAfterConstraintViolation() {
        var trainee = new Trainee();
        var failure = uniqueViolation();
        when(trainees.create(trainee)).thenThrow(failure);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertSame(failure, assertThrows(RuntimeException.class, () -> registration.createTrainee(trainee)));
            verify(trainees).create(trainee);
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    private static RuntimeException uniqueViolation() {
        return new RuntimeException(new SQLException("Driver diagnostic with values", "23505"));
    }
}
