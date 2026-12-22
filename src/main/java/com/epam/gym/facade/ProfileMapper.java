package com.epam.gym.facade;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.User;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Role;
import com.epam.gym.model.TrainingView;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.model.dto.TrainingResponse;
import com.epam.gym.model.dto.TraineeProfileResponse;
import com.epam.gym.model.dto.TraineeSummaryResponse;
import com.epam.gym.model.dto.TrainerProfileResponse;
import com.epam.gym.model.dto.TrainerSummaryResponse;

final class ProfileMapper {
    private ProfileMapper() {
    }

    static Trainee trainee(TraineeRegistrationRequest input) {
        if (input == null) {
            throw new IllegalArgumentException("Trainee details are required");
        }
        var profile = new Trainee();
        profile.setFirstName(input.firstName());
        profile.setLastName(input.lastName());
        profile.setDateOfBirth(input.dateOfBirth());
        profile.setAddress(input.address());
        return profile;
    }

    static Trainer trainer(TrainerRegistrationRequest input) {
        if (input == null) {
            throw new IllegalArgumentException("Trainer details are required");
        }
        var profile = new Trainer();
        profile.setFirstName(input.firstName());
        profile.setLastName(input.lastName());
        var type = new TrainingType();
        type.setName(input.specialization());
        profile.setSpecialization(type);
        return profile;
    }

    static Trainee trainee(TraineeUpdateRequest input) {
        if (input == null || input.active() == null) {
            throw new IllegalArgumentException("Trainee details are required");
        }
        var profile = new Trainee();
        profile.setFirstName(input.firstName());
        profile.setLastName(input.lastName());
        profile.setDateOfBirth(input.dateOfBirth());
        profile.setAddress(input.address());
        profile.setActive(input.active());
        return profile;
    }

    static Trainer trainer(TrainerUpdateRequest input) {
        if (input == null || input.active() == null) {
            throw new IllegalArgumentException("Trainer details are required");
        }
        var profile = new Trainer();
        profile.setFirstName(input.firstName());
        profile.setLastName(input.lastName());
        profile.setActive(input.active());
        return profile;
    }

    static Credentials credentials(User user) {
        return new Credentials(user.getUsername(), user.getPassword());
    }

    static TraineeSummaryResponse trainee(Trainee user) {
        return new TraineeSummaryResponse(user.getUsername(), user.getFirstName(), user.getLastName());
    }

    static TrainerSummaryResponse trainer(Trainer user) {
        return new TrainerSummaryResponse(user.getUsername(), user.getFirstName(), user.getLastName(),
                user.getSpecialization() == null ? null : user.getSpecialization().getName());
    }

    static TraineeProfileResponse traineeProfile(ProfileView<Trainee, Trainer> view) {
        var user = view.profile();
        return new TraineeProfileResponse(user.getUsername(), user.getFirstName(), user.getLastName(),
                user.getDateOfBirth(), user.getAddress(), user.isActive(),
                view.assignments().stream().map(ProfileMapper::trainer).toList());
    }

    static TrainerProfileResponse trainerProfile(ProfileView<Trainer, Trainee> view) {
        var user = view.profile();
        return new TrainerProfileResponse(user.getUsername(), user.getFirstName(), user.getLastName(),
                user.getSpecialization() == null ? null : user.getSpecialization().getName(), user.isActive(),
                view.assignments().stream().map(ProfileMapper::trainee).toList());
    }

    static TrainingResponse training(TrainingView view, Role role) {
        return new TrainingResponse(view.name(), view.date(), view.type(), view.durationMinutes(),
                role == Role.TRAINEE ? view.trainerName() : view.traineeName());
    }
}
