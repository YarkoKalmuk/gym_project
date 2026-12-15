package com.epam.gym.service;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.User;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.dto.TraineeProfileResponse;
import com.epam.gym.model.dto.TraineeSummaryResponse;
import com.epam.gym.model.dto.TrainerProfileResponse;
import com.epam.gym.model.dto.TrainerSummaryResponse;

final class ProfileMapper {
    private ProfileMapper() {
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
}
