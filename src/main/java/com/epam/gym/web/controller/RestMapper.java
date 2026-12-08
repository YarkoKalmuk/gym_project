package com.epam.gym.web.controller;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.entity.User;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.TrainingView;
import com.epam.gym.web.dto.CredentialsResponse;
import com.epam.gym.web.dto.TraineeProfileResponse;
import com.epam.gym.web.dto.TraineeRegistrationRequest;
import com.epam.gym.web.dto.TraineeSummaryResponse;
import com.epam.gym.web.dto.TraineeUpdateRequest;
import com.epam.gym.web.dto.TrainerProfileResponse;
import com.epam.gym.web.dto.TrainerRegistrationRequest;
import com.epam.gym.web.dto.TrainerSummaryResponse;
import com.epam.gym.web.dto.TrainerUpdateRequest;
import com.epam.gym.web.dto.TrainingResponse;
import com.epam.gym.web.dto.TrainingTypeResponse;

import java.util.List;

public final class RestMapper {

    private RestMapper() {
    }

    public static Trainee toTrainee(TraineeRegistrationRequest request) {
        var trainee = new Trainee();
        trainee.setFirstName(request.firstName());
        trainee.setLastName(request.lastName());
        trainee.setDateOfBirth(request.dateOfBirth());
        trainee.setAddress(request.address());
        return trainee;
    }

    public static Trainer toTrainer(TrainerRegistrationRequest request) {
        var trainer = new Trainer();
        trainer.setFirstName(request.firstName());
        trainer.setLastName(request.lastName());
        var specialization = new TrainingType();
        specialization.setName(request.specialization());
        trainer.setSpecialization(specialization);
        return trainer;
    }

    public static Trainee toTrainee(TraineeUpdateRequest request) {
        var trainee = new Trainee();
        trainee.setFirstName(request.firstName());
        trainee.setLastName(request.lastName());
        trainee.setDateOfBirth(request.dateOfBirth());
        trainee.setAddress(request.address());
        trainee.setActive(Boolean.TRUE.equals(request.active()));
        return trainee;
    }

    public static Trainer toTrainer(TrainerUpdateRequest request) {
        var trainer = new Trainer();
        trainer.setFirstName(request.firstName());
        trainer.setLastName(request.lastName());
        trainer.setActive(Boolean.TRUE.equals(request.active()));
        return trainer;
    }

    public static CredentialsResponse credentials(User profile) {
        return new CredentialsResponse(profile.getUsername(), profile.getPassword());
    }

    public static TraineeProfileResponse traineeProfile(ProfileView<Trainee, Trainer> view) {
        return new TraineeProfileResponse(view.profile().getUsername(), view.profile().getFirstName(),
                view.profile().getLastName(), view.profile().getDateOfBirth(), view.profile().getAddress(),
                view.profile().isActive(), view.assignments().stream().map(RestMapper::trainerSummary).toList());
    }

    public static TrainerProfileResponse trainerProfile(ProfileView<Trainer, Trainee> view) {
        return new TrainerProfileResponse(view.profile().getUsername(), view.profile().getFirstName(),
                view.profile().getLastName(), trainingTypeName(view.profile().getSpecialization()),
                view.profile().isActive(), view.assignments().stream().map(RestMapper::traineeSummary).toList());
    }

    public static TrainerSummaryResponse trainerSummary(Trainer trainer) {
        return new TrainerSummaryResponse(trainer.getUsername(), trainer.getFirstName(), trainer.getLastName(),
                trainingTypeName(trainer.getSpecialization()));
    }

    public static TraineeSummaryResponse traineeSummary(Trainee trainee) {
        return new TraineeSummaryResponse(trainee.getUsername(), trainee.getFirstName(), trainee.getLastName());
    }

    public static List<TrainerSummaryResponse> trainers(List<Trainer> trainers) {
        return trainers.stream().map(RestMapper::trainerSummary).toList();
    }

    public static List<TraineeSummaryResponse> trainees(List<Trainee> trainees) {
        return trainees.stream().map(RestMapper::traineeSummary).toList();
    }

    public static TrainingResponse traineeTraining(TrainingView view) {
        return new TrainingResponse(view.name(), view.date(), view.type(), view.durationMinutes(), view.trainerName());
    }

    public static TrainingResponse trainerTraining(TrainingView view) {
        return new TrainingResponse(view.name(), view.date(), view.type(), view.durationMinutes(), view.traineeName());
    }

    public static TrainingTypeResponse trainingType(TrainingType type) {
        return new TrainingTypeResponse(type.getName(), type.getId());
    }

    private static String trainingTypeName(TrainingType type) {
        return type == null ? null : type.getName();
    }
}
