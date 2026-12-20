package com.epam.gym.facade;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.model.dto.TrainingTypeResponse;
import com.epam.gym.service.AccountService;
import com.epam.gym.service.TraineeService;
import com.epam.gym.service.TrainerService;
import com.epam.gym.service.TrainingService;
import com.epam.gym.service.TrainingTypeService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApplicationModelsTest {
    @Test
    void mapsRegistrationAndUpdateRequests() {
        var date = LocalDate.of(2000, 1, 2);
        var trainee = ProfileMapper.trainee(new TraineeRegistrationRequest("First", "Last", date, "Address"));
        assertEquals("First", trainee.getFirstName());
        assertEquals("Last", trainee.getLastName());
        assertEquals(date, trainee.getDateOfBirth());
        assertEquals("Address", trainee.getAddress());
        assertFalse(trainee.isActive());

        var trainer = ProfileMapper.trainer(new TrainerRegistrationRequest("First", "Last", "yoga"));
        assertEquals("First", trainer.getFirstName());
        assertEquals("Last", trainer.getLastName());
        assertEquals("yoga", trainer.getSpecialization().getName());
        assertFalse(trainer.isActive());

        var traineeUpdate = ProfileMapper.trainee(new TraineeUpdateRequest("New", "Name", date, "Street", true));
        assertEquals("New", traineeUpdate.getFirstName());
        assertEquals("Name", traineeUpdate.getLastName());
        assertEquals(date, traineeUpdate.getDateOfBirth());
        assertEquals("Street", traineeUpdate.getAddress());
        assertTrue(traineeUpdate.isActive());

        var trainerUpdate = ProfileMapper.trainer(new TrainerUpdateRequest("New", "Name", true));
        assertEquals("New", trainerUpdate.getFirstName());
        assertEquals("Name", trainerUpdate.getLastName());
        assertTrue(trainerUpdate.isActive());
    }

    @Test
    void rejectsMissingRequestsAndActiveStates() {
        assertThrows(IllegalArgumentException.class, () -> ProfileMapper.trainee((TraineeRegistrationRequest) null));
        assertThrows(IllegalArgumentException.class, () -> ProfileMapper.trainer((TrainerRegistrationRequest) null));
        assertThrows(IllegalArgumentException.class, () -> ProfileMapper.trainee((TraineeUpdateRequest) null));
        assertThrows(IllegalArgumentException.class, () -> ProfileMapper.trainer((TrainerUpdateRequest) null));
        assertThrows(IllegalArgumentException.class,
                () -> ProfileMapper.trainee(new TraineeUpdateRequest("A", "B", null, null, null)));
        assertThrows(IllegalArgumentException.class,
                () -> ProfileMapper.trainer(new TrainerUpdateRequest("A", "B", null)));
    }

    @Test
    void mapsProfilesAssignmentsAndCredentials() {
        var trainee = new Trainee();
        trainee.setUsername("trainee");
        trainee.setFirstName("Trainee");
        trainee.setLastName("User");
        trainee.setPassword("generated");
        var trainer = new Trainer();
        trainer.setUsername("trainer");
        trainer.setFirstName("Trainer");
        trainer.setLastName("User");
        var type = new TrainingType();
        type.setName("yoga");
        trainer.setSpecialization(type);

        assertEquals(new Credentials("trainee", "generated"), ProfileMapper.credentials(trainee));
        assertEquals("yoga", ProfileMapper.traineeProfile(new ProfileView<>(trainee, List.of(trainer)))
                .trainers().getFirst().specialization());
        var profile = ProfileMapper.trainerProfile(new ProfileView<>(trainer, List.of(trainee)));
        assertEquals("yoga", profile.specialization());
        assertEquals("trainee", profile.trainees().getFirst().username());
        trainer.setSpecialization(null);
        assertNull(ProfileMapper.trainer(trainer).specialization());
        assertNull(ProfileMapper.trainerProfile(new ProfileView<>(trainer, List.of())).specialization());
    }

    @Test
    void facadeMapsTrainingTypes() {
        var typeService = mock(TrainingTypeService.class);
        var type = new TrainingType();
        type.setId(3L);
        type.setName("yoga");
        when(typeService.findAll()).thenReturn(List.of(type));
        var accounts = mock(AccountService.class);
        var credentials = new Credentials("user", "secret");
        when(accounts.matchesAny(credentials)).thenReturn(true);
        var facade = new GymFacade(mock(TraineeService.class), mock(TrainerService.class),
                mock(TrainingService.class), accounts, typeService);
        assertEquals(List.of(new TrainingTypeResponse("yoga", 3L)), facade.trainingTypes(credentials));
    }
}
