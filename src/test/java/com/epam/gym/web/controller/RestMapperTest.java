package com.epam.gym.web.controller;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.TrainingView;
import com.epam.gym.web.dto.TraineeRegistrationRequest;
import com.epam.gym.web.dto.TraineeUpdateRequest;
import com.epam.gym.web.dto.TrainerRegistrationRequest;
import com.epam.gym.web.dto.TrainerUpdateRequest;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RestMapperTest {
    @Test
    void mapsRegistrationAndUpdatePayloads() {
        var registration = RestMapper.toTrainee(new TraineeRegistrationRequest(
                "First", "Last", LocalDate.of(2000, 1, 2), "Address"));
        assertEquals("First", registration.getFirstName());
        assertEquals(LocalDate.of(2000, 1, 2), registration.getDateOfBirth());
        assertEquals("Address", registration.getAddress());

        var trainerRegistration = RestMapper.toTrainer(new TrainerRegistrationRequest("T", "R", "yoga"));
        assertEquals("yoga", trainerRegistration.getSpecialization().getName());

        var traineeUpdate = RestMapper.toTrainee(new TraineeUpdateRequest("New", "Name", null, null, false));
        assertNull(traineeUpdate.getDateOfBirth());
        assertNull(traineeUpdate.getAddress());
        assertFalse(traineeUpdate.isActive());

        var trainerUpdate = RestMapper.toTrainer(new TrainerUpdateRequest("New", "Name", true));
        assertEquals("New", trainerUpdate.getFirstName());
        assertTrue(trainerUpdate.isActive());
        assertNull(trainerUpdate.getSpecialization());
    }

    @Test
    void mapsProfilesAssignmentsTrainingsAndCatalogEntries() {
        var specialization = new TrainingType();
        specialization.setId(4L);
        specialization.setName("yoga");

        var trainer = new Trainer();
        trainer.setUsername("trainer.user");
        trainer.setFirstName("Trainer");
        trainer.setLastName("User");
        trainer.setActive(true);
        trainer.setSpecialization(specialization);
        var trainee = new Trainee();
        trainee.setUsername("trainee.user");
        trainee.setFirstName("Trainee");
        trainee.setLastName("User");
        trainee.setDateOfBirth(LocalDate.of(2000, 1, 2));
        trainee.setAddress("Street");
        trainee.setActive(true);

        var traineeResponse = RestMapper.traineeProfile(new ProfileView<>(trainee, List.of(trainer)));
        assertEquals("trainer.user", traineeResponse.trainers().getFirst().username());
        assertEquals("yoga", traineeResponse.trainers().getFirst().specialization());
        var trainerResponse = RestMapper.trainerProfile(new ProfileView<>(trainer, List.of(trainee)));
        assertEquals("trainee.user", trainerResponse.trainees().getFirst().username());
        assertEquals("yoga", trainerResponse.specialization());
        assertEquals("trainer.user", RestMapper.trainers(List.of(trainer)).getFirst().username());
        assertEquals("trainee.user", RestMapper.trainees(List.of(trainee)).getFirst().username());

        var training = new TrainingView(1L, "Session", "yoga", LocalDate.of(2025, 3, 10),
                45, "Trainee User", "Trainer User");
        assertEquals("Trainer User", RestMapper.traineeTraining(training).counterpartName());
        assertEquals("Trainee User", RestMapper.trainerTraining(training).counterpartName());
        assertEquals("yoga", RestMapper.trainingType(specialization).trainingType());
        var unspecified = new Trainer();
        var unspecifiedResponse = RestMapper.trainerProfile(new ProfileView<>(unspecified, List.of()));
        assertNull(unspecifiedResponse.specialization());
    }
}
