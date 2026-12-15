package com.epam.gym.service;

import com.epam.gym.entity.Training;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.TrainingView;
import com.epam.gym.model.TrainingInfo;
import com.epam.gym.model.dto.TrainingResponse;
import com.epam.gym.model.Role;
import com.epam.gym.repository.TraineeRepository;
import com.epam.gym.repository.TrainerRepository;
import com.epam.gym.repository.TrainingRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.logging.Logger;

@Service
@Transactional(readOnly = true)
public class TrainingService {
    private static final Logger LOG = Logger.getLogger(TrainingService.class.getName());
    private final TrainingRepository repository;
    private final AccountService accounts;
    private final TraineeRepository trainees;
    private final TrainerRepository trainers;

    public TrainingService(TrainingRepository repository, AccountService accounts,
                           TraineeRepository trainees, TrainerRepository trainers) {
        this.repository = repository;
        this.accounts = accounts;
        this.trainees = trainees;
        this.trainers = trainers;
    }

    @Transactional
    public Training create(Training training) {
        return repository.create(training);
    }

    public Training findById(Long id) {
        return repository.findById(id).orElseThrow(
                () -> new NoSuchElementException("Training not found: " + id));
    }

    public List<Training> findAll() {
        return repository.findAll();
    }

    public List<TrainingView> trainings(Credentials credentials, Role role, LocalDate from, LocalDate to,
                                        String counterpartName, String type) {
        accounts.requireAuthentication(credentials, role);
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Start date must be on or before end date");
        }

        LOG.fine("Querying training history");
        return repository.trainings(credentials.username(), role, from, to,
                normalizeFilter(counterpartName), normalizeFilter(type));
    }

    public List<TrainingResponse> trainingViews(Credentials credentials, Role role, LocalDate from, LocalDate to,
                                                String counterpartName, String type) {
        return trainings(credentials, role, from, to, counterpartName, type).stream()
                .map(view -> new TrainingResponse(view.name(), view.date(), view.type(), view.durationMinutes(),
                        role == Role.TRAINEE ? view.trainerName() : view.traineeName()))
                .toList();
    }

    @Transactional
    public Training addTraining(Credentials credentials, String traineeUsername, String trainerUsername,
                                String name, LocalDate date, String type, int durationMinutes) {
        if (credentials != null && credentials.username() != null
                && credentials.username().equals(traineeUsername)) {
            accounts.requireAuthentication(credentials, Role.TRAINEE);
        } else if (credentials != null && credentials.username() != null
                && credentials.username().equals(trainerUsername)) {
            accounts.requireAuthentication(credentials, Role.TRAINER);
        } else {
            throw AccountService.authenticationFailure();
        }
        TraineeService.requireText(traineeUsername, "Trainee username is required");
        TraineeService.requireText(trainerUsername, "Trainer username is required");
        var trainee = trainees.requireByUsername(traineeUsername);
        var trainer = trainers.requireByUsername(trainerUsername);
        String trainingTypeName = type == null ? trainer.getSpecialization().getName() : type;
        TraineeService.requireText(trainingTypeName, "Training type is required");
        var training = new Training();
        training.setTraineeId(trainee.getUserId());
        training.setTrainerId(trainer.getUserId());
        training.setName(name);
        training.setDate(date);
        training.setDurationMinutes(durationMinutes);
        var trainingType = new TrainingType();
        trainingType.setName(trainingTypeName);
        training.setType(trainingType);
        return repository.create(training);
    }

    @Transactional
    public TrainingInfo addTrainingView(Credentials credentials, String traineeUsername, String trainerUsername,
                                        String name, LocalDate date, String type, int durationMinutes) {
        return new TrainingInfo(addTraining(credentials, traineeUsername, trainerUsername, name, date, type,
                durationMinutes).getId());
    }

    private static String normalizeFilter(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
