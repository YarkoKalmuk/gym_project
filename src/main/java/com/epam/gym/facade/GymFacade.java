package com.epam.gym.facade;

import com.epam.gym.context.RequestTransactionContext;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.model.dto.TraineeProfileResponse;
import com.epam.gym.model.dto.TrainerProfileResponse;
import com.epam.gym.model.dto.TrainerSummaryResponse;
import com.epam.gym.model.dto.TrainingResponse;
import com.epam.gym.model.dto.TrainingTypeResponse;
import com.epam.gym.model.TrainingInfo;
import com.epam.gym.model.Role;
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

    public Credentials createTrainee(TraineeRegistrationRequest trainee) {
        var result = trainees.register(trainee);
        logCommitted("Trainee registered");
        return result;
    }

    public Credentials createTrainer(TrainerRegistrationRequest trainer) {
        var result = trainers.register(trainer);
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

    public List<TrainingTypeResponse> trainingTypes() {
        if (trainingTypes == null) {
            throw new IllegalStateException("Training type service is unavailable");
        }
        return trainingTypes.findAllViews();
    }

    public TraineeProfileResponse findTraineeByUsername(Credentials credentials) {
        return trainees.profileView(credentials);
    }

    public TrainerProfileResponse findTrainerByUsername(Credentials credentials) {
        return trainers.profileView(credentials);
    }

    public void changeTraineePassword(Credentials credentials, String newPassword) {
        accounts.changePassword(credentials, Role.TRAINEE, newPassword);
        logCommitted("Trainee password changed");
    }

    public void changeTrainerPassword(Credentials credentials, String newPassword) {
        accounts.changePassword(credentials, Role.TRAINER, newPassword);
        logCommitted("Trainer password changed");
    }

    public TraineeProfileResponse updateTrainee(Credentials credentials, TraineeUpdateRequest update) {
        var result = trainees.updateProfile(credentials, update);
        logCommitted("Trainee profile updated");
        return result;
    }

    public TrainerProfileResponse updateTrainer(Credentials credentials, TrainerUpdateRequest update) {
        var result = trainers.updateProfile(credentials, update);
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

    public List<TrainingResponse> findTraineeTrainings(Credentials credentials, LocalDate from, LocalDate to,
                                                   String trainerName, String trainingType) {
        return trainings.trainingViews(credentials, Role.TRAINEE, from, to, trainerName, trainingType);
    }

    public List<TrainingResponse> findTrainerTrainings(Credentials credentials, LocalDate from, LocalDate to,
                                                   String traineeName) {
        return trainings.trainingViews(credentials, Role.TRAINER, from, to, traineeName, null);
    }

    public TrainingInfo addTraining(Credentials credentials, String traineeUsername, String trainerUsername,
                                String name, LocalDate date, String type, int durationMinutes) {
        var result = trainings.addTrainingView(credentials, traineeUsername, trainerUsername,
                name, date, type, durationMinutes);
        logCommitted("Training added");
        return result;
    }

    public List<TrainerSummaryResponse> findUnassignedTrainers(Credentials credentials) {
        return trainees.unassignedTrainerViews(credentials);
    }

    public List<TrainerSummaryResponse> replaceTraineeTrainers(Credentials credentials, List<String> trainerUsernames) {
        var result = trainees.replaceTrainerViews(credentials, trainerUsernames);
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
