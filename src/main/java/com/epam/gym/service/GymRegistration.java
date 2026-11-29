package com.epam.gym.service;

import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.SQLException;
import java.util.function.Supplier;
import java.util.logging.Logger;

@Service
public class GymRegistration {
    private static final Logger LOG = Logger.getLogger(GymRegistration.class.getName());
    private static final int MAX_ATTEMPTS = 3;
    private static final String UNIQUE_VIOLATION = "23505";

    private final TraineeService trainees;
    private final TrainerService trainers;

    public GymRegistration(TraineeService trainees, TrainerService trainers) {
        this.trainees = trainees;
        this.trainers = trainers;
    }

    public Trainee createTrainee(Trainee trainee) {
        return register(() -> trainees.create(trainee));
    }

    public Trainer createTrainer(Trainer trainer) {
        return register(() -> trainers.create(trainer));
    }

    private static <T> T register(Supplier<T> create) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            return create.get();
        }
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return create.get();
            } catch (RuntimeException exception) {
                if (!isUniqueViolation(exception)) {
                    throw exception;
                }
                LOG.fine("Registration encountered a concurrent username allocation");
            }
        }
        throw new IllegalStateException("Could not allocate a unique username");
    }

    private static boolean isUniqueViolation(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && UNIQUE_VIOLATION.equals(sqlException.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
