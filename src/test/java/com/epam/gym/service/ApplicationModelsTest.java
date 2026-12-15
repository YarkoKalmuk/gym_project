package com.epam.gym.service;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Role;
import com.epam.gym.model.TrainingView;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.repository.TraineeRepository;
import com.epam.gym.repository.TrainerRepository;
import com.epam.gym.repository.TrainingRepository;
import com.epam.gym.repository.TrainingTypeRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ApplicationModelsTest {
    private static final Credentials AUTH = new Credentials("user", "password");

    @Test
    void mapsTraineeRegistrationUpdatesAndRelatedTrainers() {
        var service = spy(new TraineeService(mock(TraineeRepository.class), mock(CredentialGenerator.class),
                mock(AccountService.class), mock(TrainerRepository.class)));
        var trainee = new Trainee();
        trainee.setUserId(1L);
        trainee.setUsername("user");
        trainee.setPassword("generated");
        trainee.setFirstName("First");
        trainee.setLastName("Last");
        var type = new TrainingType();
        type.setName("yoga");
        var trainer = new Trainer();
        trainer.setUserId(2L);
        trainer.setUsername("trainer");
        trainer.setSpecialization(type);
        var profile = new ProfileView<>(trainee, List.of(trainer));
        doReturn(trainee).when(service).create(any(Trainee.class));
        doReturn(profile).when(service).traineeProfile(AUTH);
        doReturn(profile).when(service).updateTrainee(eq(AUTH), any(Trainee.class));
        doReturn(List.of(trainer)).when(service).unassignedTrainers(AUTH);
        doReturn(List.of(trainer)).when(service).replaceTrainers(AUTH, List.of("trainer"));

        assertThrows(IllegalArgumentException.class, () -> service.register(null));
        assertEquals(new Credentials("user", "generated"), service.register(
                new TraineeRegistrationRequest("First", "Last", LocalDate.of(2000, 1, 2), "Address")));
        verify(service).create(argThat(value -> value.getFirstName().equals("First")
                && value.getDateOfBirth().equals(LocalDate.of(2000, 1, 2))
                && value.getAddress().equals("Address") && !value.isActive()));
        assertEquals("yoga", service.profileView(AUTH).trainers().getFirst().specialization());
        assertThrows(IllegalArgumentException.class, () -> service.updateProfile(AUTH, null));
        assertEquals("user", service.updateProfile(AUTH,
                new TraineeUpdateRequest("New", "Name", null, "Street", true)).username());
        verify(service).updateTrainee(eq(AUTH), argThat(value -> value.getFirstName().equals("New")
                && value.getAddress().equals("Street") && value.isActive()));
        assertEquals("trainer", service.unassignedTrainerViews(AUTH).getFirst().username());
        assertEquals("trainer", service.replaceTrainerViews(AUTH, List.of("trainer")).getFirst().username());
    }

    @Test
    void mapsTrainerRegistrationAndProfile() {
        var service = spy(new TrainerService(mock(TrainerRepository.class), mock(CredentialGenerator.class),
                mock(AccountService.class)));
        var trainer = new Trainer();
        trainer.setUsername("trainer");
        trainer.setPassword("generated");
        trainer.setFirstName("First");
        var trainee = new Trainee();
        trainee.setUsername("trainee");
        var profile = new ProfileView<>(trainer, List.of(trainee));
        doReturn(trainer).when(service).create(any(Trainer.class));
        doReturn(profile).when(service).trainerProfile(AUTH);
        doReturn(profile).when(service).updateTrainer(eq(AUTH), any(Trainer.class));

        assertThrows(IllegalArgumentException.class, () -> service.register(null));
        assertEquals(new Credentials("trainer", "generated"),
                service.register(new TrainerRegistrationRequest("First", "Last", "yoga")));
        verify(service).create(argThat(value -> value.getSpecialization().getName().equals("yoga")
                && !value.isActive()));
        assertEquals("trainee", service.profileView(AUTH).trainees().getFirst().username());
        assertNull(service.profileView(AUTH).specialization());
        assertThrows(IllegalArgumentException.class, () -> service.updateProfile(AUTH, null));
        assertEquals("trainer", service.updateProfile(AUTH, new TrainerUpdateRequest("New", "Name", true))
                .username());
        verify(service).updateTrainer(eq(AUTH), argThat(value -> value.getFirstName().equals("New")
                && value.isActive()));
    }

    @Test
    void mapsCreatedTrainingAndTrainingTypes() {
        var service = spy(new TrainingService(mock(TrainingRepository.class), mock(AccountService.class),
                mock(TraineeRepository.class), mock(TrainerRepository.class)));
        var training = new Training();
        training.setId(42L);
        var date = LocalDate.of(2026, 1, 2);
        doReturn(training).when(service).addTraining(AUTH, "trainee", "trainer", "Session", date, "yoga", 30);
        assertEquals(42L, service.addTrainingView(AUTH, "trainee", "trainer", "Session", date, "yoga", 30).id());

        var repository = mock(TrainingTypeRepository.class);
        var type = new TrainingType();
        type.setId(3L);
        type.setName("yoga");
        when(repository.findAll()).thenReturn(List.of(type));
        var views = new TrainingTypeService(repository).findAllViews();
        assertEquals(3L, views.getFirst().trainingTypeId());
        assertEquals("yoga", views.getFirst().trainingType());
    }

    @Test
    void mapsTrainingHistoryForEachRole() {
        var service = spy(new TrainingService(mock(TrainingRepository.class), mock(AccountService.class),
                mock(TraineeRepository.class), mock(TrainerRepository.class)));
        var date = LocalDate.of(2026, 1, 2);
        var history = List.of(new TrainingView(1L, "Yoga", "yoga", date, 30, "Trainee", "Trainer"));
        doReturn(history).when(service).trainings(AUTH, Role.TRAINEE, null, null, null, null);
        doReturn(history).when(service).trainings(AUTH, Role.TRAINER, null, null, null, null);

        assertEquals("Trainer", service.trainingViews(AUTH, Role.TRAINEE, null, null, null, null)
                .getFirst().counterpartName());
        assertEquals("Trainee", service.trainingViews(AUTH, Role.TRAINER, null, null, null, null)
                .getFirst().counterpartName());
    }
}
