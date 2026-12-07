package com.epam.gym.facade;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.context.RequestTransactionContext;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.TrainingView;
import com.epam.gym.repository.Role;
import com.epam.gym.service.AccountService;
import com.epam.gym.service.TraineeService;
import com.epam.gym.service.TrainerService;
import com.epam.gym.service.TrainingService;
import com.epam.gym.service.TrainingTypeService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Logger;

@Component
public class GymFacade {
    private static final Logger LOG = Logger.getLogger(GymFacade.class.getName());
    private final TraineeService trainees;
    private final TrainerService trainers;
    private final TrainingService trainings;
    private final AccountService accounts;
    private final TrainingTypeService trainingTypes;

    @Autowired
    public GymFacade(TraineeService trainees, TrainerService trainers, TrainingService trainings,
                     AccountService accounts, TrainingTypeService trainingTypes) {
        this.trainees = trainees;
        this.trainers = trainers;
        this.trainings = trainings;
        this.accounts = accounts;
        this.trainingTypes = trainingTypes;
    }

    public GymFacade(TraineeService trainees, TrainerService trainers, TrainingService trainings, AccountService accounts) {
        this(trainees, trainers, trainings, accounts, null);
    }

    public Trainee createTrainee(Trainee trainee) {
        var result = trainees.create(trainee);
        logCommitted("Trainee registered");
        return result;
    }

    public Trainer createTrainer(Trainer trainer) {
        var result = trainers.create(trainer);
        logCommitted("Trainer registered");
        return result;
    }

    public boolean matchesTrainee(Credentials credentials) {
        return accounts.matches(credentials, Role.TRAINEE);
    }

    public boolean matchesTrainer(Credentials credentials) {
        return accounts.matches(credentials, Role.TRAINER);
    }

    public boolean matchesAny(Credentials credentials) {
        return accounts.matchesAny(credentials);
    }

    public void changePassword(Credentials credentials, String newPassword) {
        accounts.changePassword(credentials, newPassword);
        logCommitted("Account password changed");
    }

    public List<TrainingType> trainingTypes() {
        if (trainingTypes == null) {
            throw new IllegalStateException("Training type service is unavailable");
        }
        return trainingTypes.findAll();
    }

    public ProfileView<Trainee, Trainer> findTraineeByUsername(Credentials credentials) {
        return trainees.traineeProfile(credentials);
    }

    public ProfileView<Trainer, Trainee> findTrainerByUsername(Credentials credentials) {
        return trainers.trainerProfile(credentials);
    }

    public void changeTraineePassword(Credentials credentials, String newPassword) {
        accounts.changePassword(credentials, Role.TRAINEE, newPassword);
        logCommitted("Trainee password changed");
    }

    public void changeTrainerPassword(Credentials credentials, String newPassword) {
        accounts.changePassword(credentials, Role.TRAINER, newPassword);
        logCommitted("Trainer password changed");
    }

    public ProfileView<Trainee, Trainer> updateTrainee(Credentials credentials, Trainee update) {
        var result = trainees.updateTrainee(credentials, update);
        logCommitted("Trainee profile updated");
        return result;
    }

    public ProfileView<Trainer, Trainee> updateTrainer(Credentials credentials, Trainer update) {
        var result = trainers.updateTrainer(credentials, update);
        logCommitted("Trainer profile updated");
        return result;
    }

    public void setTraineeActive(Credentials credentials, boolean active) {
        accounts.changeActiveState(credentials, Role.TRAINEE, active);
        logCommitted("Trainee active state changed");
    }

    public void setTrainerActive(Credentials credentials, boolean active) {
        accounts.changeActiveState(credentials, Role.TRAINER, active);
        logCommitted("Trainer active state changed");
    }

    public void deleteTraineeByUsername(Credentials credentials) {
        trainees.deleteTrainee(credentials);
        logCommitted("Trainee deleted");
    }

    public List<TrainingView> findTraineeTrainings(Credentials credentials, LocalDate from, LocalDate to,
                                                   String trainerName, String trainingType) {
        return trainings.trainings(credentials, Role.TRAINEE, from, to, trainerName, trainingType);
    }

    public List<TrainingView> findTrainerTrainings(Credentials credentials, LocalDate from, LocalDate to,
                                                   String traineeName) {
        return trainings.trainings(credentials, Role.TRAINER, from, to, traineeName, null);
    }

    public Training addTraining(Credentials credentials, String traineeUsername, String trainerUsername,
                                String name, LocalDate date, String type, int durationMinutes) {
        var result = trainings.addTraining(credentials, traineeUsername, trainerUsername,
                name, date, type, durationMinutes);
        logCommitted("Training added");
        return result;
    }

    public List<Trainer> findUnassignedTrainers(Credentials credentials) {
        return trainees.unassignedTrainers(credentials);
    }

    public List<Trainer> replaceTraineeTrainers(Credentials credentials, List<String> trainerUsernames) {
        var result = trainees.replaceTrainers(credentials, trainerUsernames);
        logCommitted("Trainee trainer assignments updated");
        return result;
    }

    private static void logCommitted(String message) {
        String event = withTransactionId(message);
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            LOG.info(event);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                LOG.info(event);
            }
        });
    }

    private static String withTransactionId(String message) {
        String transactionId = RequestTransactionContext.get();
        return transactionId == null ? message : message + " transactionId=" + transactionId;
    }
}
