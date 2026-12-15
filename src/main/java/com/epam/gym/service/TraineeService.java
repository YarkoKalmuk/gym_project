package com.epam.gym.service;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Role;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TraineeProfileResponse;
import com.epam.gym.model.dto.TrainerSummaryResponse;
import com.epam.gym.repository.TraineeRepository;
import com.epam.gym.repository.TrainerRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class TraineeService {
    private final TraineeRepository repository;
    private final CredentialGenerator credentials;
    private final AccountService accounts;
    private final TrainerRepository trainers;

    public TraineeService(TraineeRepository repository, CredentialGenerator credentials,
                          AccountService accounts, TrainerRepository trainers) {
        this.repository = repository;
        this.credentials = credentials;
        this.accounts = accounts;
        this.trainers = trainers;
    }

    public Trainee create(Trainee profile) {
        if (profile == null || profile.getUserId() != null) {
            throw new IllegalArgumentException("New profile must be non-null and have no ID");
        }
        return credentials.register(() -> {
            credentials.requireRoleAvailable(profile.getFirstName(), profile.getLastName(), Role.TRAINEE);
            profile.setUsername(credentials.generateUsername(profile.getFirstName(), profile.getLastName()));
            profile.setPassword(credentials.generatePassword());
            return repository.create(profile);
        });
    }

    public Credentials register(TraineeRegistrationRequest input) {
        if (input == null) {
            throw new IllegalArgumentException("Trainee details are required");
        }
        var profile = new Trainee();
        profile.setFirstName(input.firstName());
        profile.setLastName(input.lastName());
        profile.setDateOfBirth(input.dateOfBirth());
        profile.setAddress(input.address());
        return ProfileMapper.credentials(create(profile));
    }

    @Transactional(readOnly = true)
    public TraineeProfileResponse profileView(Credentials credentials) {
        return ProfileMapper.traineeProfile(traineeProfile(credentials));
    }

    @Transactional
    public TraineeProfileResponse updateProfile(Credentials credentials, TraineeUpdateRequest input) {
        if (input == null || input.active() == null) {
            throw new IllegalArgumentException("Trainee details are required");
        }
        var profile = new Trainee();
        profile.setFirstName(input.firstName());
        profile.setLastName(input.lastName());
        profile.setDateOfBirth(input.dateOfBirth());
        profile.setAddress(input.address());
        profile.setActive(input.active());
        return ProfileMapper.traineeProfile(updateTrainee(credentials, profile));
    }

    @Transactional(readOnly = true)
    public List<TrainerSummaryResponse> unassignedTrainerViews(Credentials credentials) {
        return unassignedTrainers(credentials).stream().map(ProfileMapper::trainer).toList();
    }

    @Transactional
    public List<TrainerSummaryResponse> replaceTrainerViews(Credentials credentials, List<String> usernames) {
        return replaceTrainers(credentials, usernames).stream().map(ProfileMapper::trainer).toList();
    }

    public Trainee update(Trainee profile) {
        var existing = findById(profile.getUserId());
        profile.setUsername(existing.getUsername());
        profile.setPassword(existing.getPassword());
        return repository.update(profile);
    }

    public Trainee findById(Long id) {
        return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Trainee not found: " + id));
    }

    public List<Trainee> findAll() {
        return repository.findAll();
    }

    public void deleteById(Long id) {
        repository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public ProfileView<Trainee, Trainer> traineeProfile(Credentials credentials) {
        accounts.requireAuthentication(credentials, Role.TRAINEE);
        var profile = repository.requireByUsername(credentials.username());
        return new ProfileView<>(profile, repository.assignedTrainers(profile.getUserId()));
    }

    @Transactional
    public ProfileView<Trainee, Trainer> updateTrainee(Credentials credentials, Trainee update) {
        accounts.requireAuthentication(credentials, Role.TRAINEE);
        if (update == null) {
            throw new IllegalArgumentException("Trainee details are required");
        }
        validateNames(update.getFirstName(), update.getLastName());

        var trainee = repository.requireByUsername(credentials.username());
        trainee.setFirstName(update.getFirstName());
        trainee.setLastName(update.getLastName());
        trainee.setDateOfBirth(update.getDateOfBirth());
        trainee.setAddress(update.getAddress());
        trainee.setActive(update.isActive());
        return new ProfileView<>(repository.update(trainee), repository.assignedTrainers(trainee.getUserId()));
    }

    @Transactional
    public void deleteTrainee(Credentials credentials) {
        accounts.requireAuthentication(credentials, Role.TRAINEE);
        repository.deleteById(repository.requireByUsername(credentials.username()).getUserId());
    }

    @Transactional(readOnly = true)
    public List<Trainer> unassignedTrainers(Credentials credentials) {
        accounts.requireAuthentication(credentials, Role.TRAINEE);
        return trainers.unassignedTrainers(repository.requireByUsername(credentials.username()).getUserId());
    }

    @Transactional
    public List<Trainer> replaceTrainers(Credentials credentials, List<String> trainerUsernames) {
        accounts.requireAuthentication(credentials, Role.TRAINEE);
        if (trainerUsernames == null) {
            throw new IllegalArgumentException("Trainer list is required");
        }
        var usernames = new HashSet<String>();
        for (String username : trainerUsernames) {
            requireText(username, "Trainer username is required");
            usernames.add(username);
        }
        var trainee = repository.requireByUsername(credentials.username());
        var requested = usernames.stream().map(trainers::requireByUsername).toList();
        repository.replaceTrainers(trainee, requested);
        return repository.assignedTrainers(trainee.getUserId());
    }

    static void validateNames(String firstName, String lastName) {
        requireText(firstName, "First name is required");
        requireText(lastName, "Last name is required");
    }

    static void requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }
}
