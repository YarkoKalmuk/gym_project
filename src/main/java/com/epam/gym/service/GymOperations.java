package com.epam.gym.service;

import com.epam.gym.dao.GymOperationsDao;
import com.epam.gym.dao.GymOperationsDao.Role;
import com.epam.gym.dao.TraineeDao;
import com.epam.gym.dao.TrainerDao;
import com.epam.gym.dao.TrainingDao;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.model.TrainingType;
import com.epam.gym.model.TrainingView;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

@Service
@Transactional(readOnly = true)
public class GymOperations {
    private static final Logger LOG = Logger.getLogger(GymOperations.class.getName());

    private final GymOperationsDao operations;
    private final TraineeDao trainees;
    private final TrainerDao trainers;
    private final TrainingDao trainings;
    private final PasswordEncoder passwordEncoder;

    public GymOperations(GymOperationsDao operations, TraineeDao trainees, TrainerDao trainers,
                         TrainingDao trainings, PasswordEncoder passwordEncoder) {
        this.operations = operations;
        this.trainees = trainees;
        this.trainers = trainers;
        this.trainings = trainings;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean matches(Credentials credentials, Role role) {
        boolean matched = matchingHash(credentials, role).isPresent();
        if (!matched) {
            LOG.warning("Gym authentication rejected");
        }
        return matched;
    }

    public ProfileView<Trainee, Trainer> traineeProfile(Credentials credentials) {
        requireAuthentication(credentials, Role.TRAINEE);
        return operations.traineeProfile(credentials.username());
    }

    public ProfileView<Trainer, Trainee> trainerProfile(Credentials credentials) {
        requireAuthentication(credentials, Role.TRAINER);
        return operations.trainerProfile(credentials.username());
    }

    @Transactional
    public void changePassword(Credentials credentials, Role role, String newPassword) {
        String currentHash = requireAuthentication(credentials, role);
        requireText(newPassword, "New password is required");
        if (!operations.replacePassword(credentials.username(), currentHash, passwordEncoder.encode(newPassword))) {
            throw new IllegalStateException("Password was changed by another operation");
        }
    }

    @Transactional
    public ProfileView<Trainee, Trainer> updateTrainee(Credentials credentials, Trainee update) {
        requireAuthentication(credentials, Role.TRAINEE);
        if (update == null || update.getDateOfBirth() == null) {
            throw new IllegalArgumentException("Trainee details and date of birth are required");
        }
        validateNames(update.getFirstName(), update.getLastName());
        requireText(update.getAddress(), "Address is required");

        var profile = operations.traineeProfile(credentials.username());
        var trainee = profile.profile();
        trainee.setFirstName(update.getFirstName());
        trainee.setLastName(update.getLastName());
        trainee.setDateOfBirth(update.getDateOfBirth());
        trainee.setAddress(update.getAddress());
        trainee.setActive(update.isActive());
        return new ProfileView<>(trainees.update(trainee), profile.assignments());
    }

    @Transactional
    public ProfileView<Trainer, Trainee> updateTrainer(Credentials credentials, Trainer update) {
        requireAuthentication(credentials, Role.TRAINER);
        if (update == null) {
            throw new IllegalArgumentException("Trainer details are required");
        }
        validateNames(update.getFirstName(), update.getLastName());

        var profile = operations.trainerProfile(credentials.username());
        var trainer = profile.profile();
        trainer.setFirstName(update.getFirstName());
        trainer.setLastName(update.getLastName());
        trainer.setActive(update.isActive());
        return new ProfileView<>(trainers.update(trainer), profile.assignments());
    }

    @Transactional
    public void changeActiveState(Credentials credentials, Role role, boolean active) {
        requireAuthentication(credentials, role);
        operations.changeActiveState(credentials.username(), active);
    }

    @Transactional
    public void deleteTrainee(Credentials credentials) {
        requireAuthentication(credentials, Role.TRAINEE);
        trainees.deleteById(operations.traineeProfile(credentials.username()).profile().getUserId());
    }

    public List<TrainingView> trainings(Credentials credentials, Role role, LocalDate from, LocalDate to,
                                        String counterpartName, String type) {
        requireAuthentication(credentials, role);
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Start date must be on or before end date");
        }
        LOG.fine("Querying training history");
        return operations.trainings(credentials.username(), role, from, to,
                normalizeFilter(counterpartName), normalizeFilter(type));
    }

    @Transactional
    public Training addTraining(Credentials credentials, String traineeUsername, String trainerUsername,
                                String name, LocalDate date, String type, int durationMinutes) {
        if (credentials != null && credentials.username() != null
                && credentials.username().equals(traineeUsername)) {
            requireAuthentication(credentials, Role.TRAINEE);
        } else if (credentials != null && credentials.username() != null
                && credentials.username().equals(trainerUsername)) {
            requireAuthentication(credentials, Role.TRAINER);
        } else {
            throw authenticationFailure();
        }
        requireText(traineeUsername, "Trainee username is required");
        requireText(trainerUsername, "Trainer username is required");
        requireText(type, "Training type is required");
        var training = new Training();
        training.setTraineeId(operations.traineeProfile(traineeUsername).profile().getUserId());
        training.setTrainerId(operations.trainerProfile(trainerUsername).profile().getUserId());
        training.setName(name);
        training.setDate(date);
        training.setDurationMinutes(durationMinutes);
        var trainingType = new TrainingType();
        trainingType.setName(type);
        training.setType(trainingType);
        return trainings.create(training);
    }

    public List<Trainer> unassignedTrainers(Credentials credentials) {
        requireAuthentication(credentials, Role.TRAINEE);
        return operations.unassignedTrainers(credentials.username());
    }

    @Transactional
    public List<Trainer> replaceTrainers(Credentials credentials, List<String> trainerUsernames) {
        requireAuthentication(credentials, Role.TRAINEE);
        if (trainerUsernames == null) {
            throw new IllegalArgumentException("Trainer list is required");
        }
        var usernames = new HashSet<String>();
        for (String username : trainerUsernames) {
            requireText(username, "Trainer username is required");
            usernames.add(username);
        }
        return operations.replaceTrainers(credentials.username(), usernames);
    }

    private Optional<String> matchingHash(Credentials credentials, Role role) {
        if (credentials == null || credentials.username() == null || credentials.username().isBlank()
                || credentials.password() == null || credentials.password().isBlank()) {
            return Optional.empty();
        }
        return operations.findPasswordHash(credentials.username(), role)
                .filter(hash -> passwordEncoder.matches(credentials.password(), hash));
    }

    private String requireAuthentication(Credentials credentials, Role role) {
        return matchingHash(credentials, role).orElseThrow(GymOperations::authenticationFailure);
    }

    private static SecurityException authenticationFailure() {
        LOG.warning("Gym authentication rejected");
        return new SecurityException("Invalid credentials or access denied");
    }

    private static String normalizeFilter(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static void validateNames(String firstName, String lastName) {
        requireText(firstName, "First name is required");
        requireText(lastName, "Last name is required");
    }

    private static void requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }
}
