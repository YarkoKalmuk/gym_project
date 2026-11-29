package com.epam.gym.facade;

import com.epam.gym.dao.GymOperationsDao.Role;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.model.TrainingView;
import com.epam.gym.service.GymOperations;
import com.epam.gym.service.GymRegistration;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Logger;

@Component
public class GymFacade {
    private static final Logger LOG = Logger.getLogger(GymFacade.class.getName());
    private final GymRegistration registration;
    private final GymOperations operations;

    public GymFacade(GymRegistration registration, GymOperations operations) {
        this.registration = registration;
        this.operations = operations;
    }

    public Trainee createTrainee(Trainee trainee) {
        var result = registration.createTrainee(trainee);
        logCommitted("Trainee registered");
        return result;
    }

    public Trainer createTrainer(Trainer trainer) {
        var result = registration.createTrainer(trainer);
        logCommitted("Trainer registered");
        return result;
    }

    public boolean matchesTrainee(Credentials credentials) {
        return operations.matches(credentials, Role.TRAINEE);
    }

    public boolean matchesTrainer(Credentials credentials) {
        return operations.matches(credentials, Role.TRAINER);
    }

    public ProfileView<Trainee, Trainer> findTraineeByUsername(Credentials credentials) {
        return operations.traineeProfile(credentials);
    }

    public ProfileView<Trainer, Trainee> findTrainerByUsername(Credentials credentials) {
        return operations.trainerProfile(credentials);
    }

    public void changeTraineePassword(Credentials credentials, String newPassword) {
        operations.changePassword(credentials, Role.TRAINEE, newPassword);
        logCommitted("Trainee password changed");
    }

    public void changeTrainerPassword(Credentials credentials, String newPassword) {
        operations.changePassword(credentials, Role.TRAINER, newPassword);
        logCommitted("Trainer password changed");
    }

    public ProfileView<Trainee, Trainer> updateTrainee(Credentials credentials, Trainee update) {
        var result = operations.updateTrainee(credentials, update);
        logCommitted("Trainee profile updated");
        return result;
    }

    public ProfileView<Trainer, Trainee> updateTrainer(Credentials credentials, Trainer update) {
        var result = operations.updateTrainer(credentials, update);
        logCommitted("Trainer profile updated");
        return result;
    }

    public void setTraineeActive(Credentials credentials, boolean active) {
        operations.changeActiveState(credentials, Role.TRAINEE, active);
        logCommitted("Trainee active state changed");
    }

    public void setTrainerActive(Credentials credentials, boolean active) {
        operations.changeActiveState(credentials, Role.TRAINER, active);
        logCommitted("Trainer active state changed");
    }

    public void deleteTraineeByUsername(Credentials credentials) {
        operations.deleteTrainee(credentials);
        logCommitted("Trainee deleted");
    }

    public List<TrainingView> findTraineeTrainings(Credentials credentials, LocalDate from, LocalDate to,
                                                   String trainerName, String trainingType) {
        return operations.trainings(credentials, Role.TRAINEE, from, to, trainerName, trainingType);
    }

    public List<TrainingView> findTrainerTrainings(Credentials credentials, LocalDate from, LocalDate to,
                                                   String traineeName) {
        return operations.trainings(credentials, Role.TRAINER, from, to, traineeName, null);
    }

    public Training addTraining(Credentials credentials, String traineeUsername, String trainerUsername,
                                String name, LocalDate date, String type, int durationMinutes) {
        var result = operations.addTraining(credentials, traineeUsername, trainerUsername,
                name, date, type, durationMinutes);
        logCommitted("Training added");
        return result;
    }

    public List<Trainer> findUnassignedTrainers(Credentials credentials) {
        return operations.unassignedTrainers(credentials);
    }

    public List<Trainer> replaceTraineeTrainers(Credentials credentials, List<String> trainerUsernames) {
        var result = operations.replaceTrainers(credentials, trainerUsernames);
        logCommitted("Trainee trainer assignments updated");
        return result;
    }

    private static void logCommitted(String message) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            LOG.info(message);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                LOG.info(message);
            }
        });
    }
}
