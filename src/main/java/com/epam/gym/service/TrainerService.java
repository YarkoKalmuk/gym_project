package com.epam.gym.service;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Role;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.model.dto.TrainerProfileResponse;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.repository.TrainerRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class TrainerService {
    private final TrainerRepository repository;
    private final CredentialGenerator credentials;
    private final AccountService accounts;

    public TrainerService(TrainerRepository repository, CredentialGenerator credentials, AccountService accounts) {
        this.repository = repository;
        this.credentials = credentials;
        this.accounts = accounts;
    }

    public Trainer create(Trainer profile) {
        if (profile == null || profile.getUserId() != null) {
            throw new IllegalArgumentException("New profile must be non-null and have no ID");
        }
        return credentials.register(() -> {
            credentials.requireRoleAvailable(profile.getFirstName(), profile.getLastName(), Role.TRAINER);
            profile.setUsername(credentials.generateUsername(profile.getFirstName(), profile.getLastName()));
            profile.setPassword(credentials.generatePassword());
            return repository.create(profile);
        });
    }

    public Credentials register(TrainerRegistrationRequest input) {
        if (input == null) {
            throw new IllegalArgumentException("Trainer details are required");
        }
        var profile = new Trainer();
        profile.setFirstName(input.firstName());
        profile.setLastName(input.lastName());
        var type = new TrainingType();
        type.setName(input.specialization());
        profile.setSpecialization(type);
        return ProfileMapper.credentials(create(profile));
    }

    @Transactional(readOnly = true)
    public TrainerProfileResponse profileView(Credentials credentials) {
        return ProfileMapper.trainerProfile(trainerProfile(credentials));
    }

    @Transactional
    public TrainerProfileResponse updateProfile(Credentials credentials, TrainerUpdateRequest input) {
        if (input == null || input.active() == null) {
            throw new IllegalArgumentException("Trainer details are required");
        }
        var profile = new Trainer();
        profile.setFirstName(input.firstName());
        profile.setLastName(input.lastName());
        profile.setActive(input.active());
        return ProfileMapper.trainerProfile(updateTrainer(credentials, profile));
    }

    public Trainer update(Trainer profile) {
        var existing = findById(profile.getUserId());
        profile.setUsername(existing.getUsername());
        profile.setPassword(existing.getPassword());
        return repository.update(profile);
    }

    public Trainer findById(Long id) {
        return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Trainer not found: " + id));
    }

    public List<Trainer> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public ProfileView<Trainer, Trainee> trainerProfile(Credentials credentials) {
        accounts.requireAuthentication(credentials, Role.TRAINER);
        var profile = repository.requireByUsername(credentials.username());
        return new ProfileView<>(profile, repository.assignedTrainees(profile.getUserId()));
    }

    @Transactional
    public ProfileView<Trainer, Trainee> updateTrainer(Credentials credentials, Trainer update) {
        accounts.requireAuthentication(credentials, Role.TRAINER);
        if (update == null) {
            throw new IllegalArgumentException("Trainer details are required");
        }
        TraineeService.validateNames(update.getFirstName(), update.getLastName());

        var trainer = repository.requireByUsername(credentials.username());
        trainer.setFirstName(update.getFirstName());
        trainer.setLastName(update.getLastName());
        trainer.setActive(update.isActive());
        return new ProfileView<>(repository.update(trainer), repository.assignedTrainees(trainer.getUserId()));
    }
}
