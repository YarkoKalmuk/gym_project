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
        var result = ProfileMapper.credentials(trainees.create(ProfileMapper.trainee(trainee)));
        logCommitted("Trainee registered");
        return result;
    }

    public Credentials createTrainer(TrainerRegistrationRequest trainer) {
        var result = ProfileMapper.credentials(trainers.create(ProfileMapper.trainer(trainer)));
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
        requireAny(credentials);
        accounts.changePassword(credentials, newPassword);
        logCommitted("Account password changed");
    }

    public List<TrainingTypeResponse> trainingTypes(Credentials credentials) {
        requireAny(credentials);
        if (trainingTypes == null) {
            throw new IllegalStateException("Training type service is unavailable");
        }
        return trainingTypes.findAll().stream()
                .map(type -> new TrainingTypeResponse(type.getName(), type.getId())).toList();
    }

    public TraineeProfileResponse findTraineeByUsername(Credentials credentials) {
        requireRole(credentials, Role.TRAINEE);
        return ProfileMapper.traineeProfile(trainees.traineeProfile(credentials));
    }

    public TrainerProfileResponse findTrainerByUsername(Credentials credentials) {
        requireRole(credentials, Role.TRAINER);
        return ProfileMapper.trainerProfile(trainers.trainerProfile(credentials));
    }

    public void changeTraineePassword(Credentials credentials, String newPassword) {
        requireRole(credentials, Role.TRAINEE);
        accounts.changePassword(credentials, Role.TRAINEE, newPassword);
        logCommitted("Trainee password changed");
    }

    public void changeTrainerPassword(Credentials credentials, String newPassword) {
        requireRole(credentials, Role.TRAINER);
        accounts.changePassword(credentials, Role.TRAINER, newPassword);
        logCommitted("Trainer password changed");
    }

    public TraineeProfileResponse updateTrainee(Credentials credentials, TraineeUpdateRequest update) {
        requireRole(credentials, Role.TRAINEE);
        var result = ProfileMapper.traineeProfile(trainees.updateTrainee(credentials, ProfileMapper.trainee(update)));
        logCommitted("Trainee profile updated");
        return result;
    }

    public TrainerProfileResponse updateTrainer(Credentials credentials, TrainerUpdateRequest update) {
        requireRole(credentials, Role.TRAINER);
        var result = ProfileMapper.trainerProfile(trainers.updateTrainer(credentials, ProfileMapper.trainer(update)));
        logCommitted("Trainer profile updated");
        return result;
    }

    public void setTraineeActive(Credentials credentials, boolean active) {
        requireRole(credentials, Role.TRAINEE);
        accounts.changeActiveState(credentials.username(), active);
        logCommitted("Trainee active state changed");
    }

    public void setTrainerActive(Credentials credentials, boolean active) {
        requireRole(credentials, Role.TRAINER);
        accounts.changeActiveState(credentials.username(), active);
        logCommitted("Trainer active state changed");
    }

    public void deleteTraineeByUsername(Credentials credentials) {
        requireRole(credentials, Role.TRAINEE);
        trainees.deleteTrainee(credentials);
        logCommitted("Trainee deleted");
    }

    public List<TrainingResponse> findTraineeTrainings(Credentials credentials, LocalDate from, LocalDate to,
                                                   String trainerName, String trainingType) {
        requireRole(credentials, Role.TRAINEE);
        return trainings.trainings(credentials, Role.TRAINEE, from, to, trainerName, trainingType).stream()
                .map(view -> ProfileMapper.training(view, Role.TRAINEE)).toList();
    }

    public List<TrainingResponse> findTrainerTrainings(Credentials credentials, LocalDate from, LocalDate to,
                                                   String traineeName) {
        requireRole(credentials, Role.TRAINER);
        return trainings.trainings(credentials, Role.TRAINER, from, to, traineeName, null).stream()
                .map(view -> ProfileMapper.training(view, Role.TRAINER)).toList();
    }

    public TrainingInfo addTraining(Credentials credentials, String traineeUsername, String trainerUsername,
                                String name, LocalDate date, String type, int durationMinutes) {
        if (credentials != null && credentials.username() != null && credentials.username().equals(traineeUsername)) {
            requireRole(credentials, Role.TRAINEE);
        } else if (credentials != null && credentials.username() != null
                && credentials.username().equals(trainerUsername)) {
            requireRole(credentials, Role.TRAINER);
        } else {
            throw new SecurityException("Invalid credentials or access denied");
        }
        var result = trainings.addTrainingView(credentials, traineeUsername, trainerUsername,
                name, date, type, durationMinutes);
        logCommitted("Training added");
        return result;
    }

    public List<TrainerSummaryResponse> findUnassignedTrainers(Credentials credentials) {
        requireRole(credentials, Role.TRAINEE);
        return trainees.unassignedTrainers(credentials).stream().map(ProfileMapper::trainer).toList();
    }

    public List<TrainerSummaryResponse> replaceTraineeTrainers(Credentials credentials, List<String> trainerUsernames) {
        requireRole(credentials, Role.TRAINEE);
        var result = trainees.replaceTrainers(credentials, trainerUsernames).stream()
                .map(ProfileMapper::trainer).toList();
        logCommitted("Trainee trainer assignments updated");
        return result;
    }

    private void requireRole(Credentials credentials, Role role) {
        if (!accounts.matches(credentials, role)) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }

    private void requireAny(Credentials credentials) {
        if (!accounts.matchesAny(credentials)) {
            throw new SecurityException("Invalid credentials or access denied");
        }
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
