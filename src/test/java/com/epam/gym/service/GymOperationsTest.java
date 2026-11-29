package com.epam.gym.service;

import com.epam.gym.dao.GymOperationsDao;
import com.epam.gym.dao.TraineeDao;
import com.epam.gym.dao.TrainerDao;
import com.epam.gym.dao.TrainingDao;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.model.TrainingType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.epam.gym.dao.GymOperationsDao.Role.TRAINEE;
import static com.epam.gym.dao.GymOperationsDao.Role.TRAINER;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GymOperationsTest {
    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);
    private static final Credentials TRAINEE_CREDENTIALS = new Credentials("trainee", "secret");
    private static final Credentials TRAINER_CREDENTIALS = new Credentials("trainer", "secret");
    private final GymOperationsDao dao = mock(GymOperationsDao.class);
    private final TraineeDao trainees = mock(TraineeDao.class);
    private final TrainerDao trainers = mock(TrainerDao.class);
    private final TrainingDao trainings = mock(TrainingDao.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final GymOperations service = new GymOperations(dao, trainees, trainers, trainings, encoder);

    @Test
    void rejectsBlankCredentialsBeforeAccessingStorage() {
        assertFalse(service.matches(null, TRAINEE));
        assertFalse(service.matches(new Credentials(" ", "secret"), TRAINEE));
        assertFalse(service.matches(new Credentials("trainee", ""), TRAINEE));
        verifyNoInteractions(dao, encoder);
    }

    @Test
    void rejectedAuthenticationPreventsProtectedReadsAndWrites() {
        assertThrows(SecurityException.class, () -> service.traineeProfile(TRAINEE_CREDENTIALS));
        assertThrows(SecurityException.class, () -> service.deleteTrainee(TRAINEE_CREDENTIALS));
        assertThrows(SecurityException.class, () -> service.trainerProfile(TRAINER_CREDENTIALS));
        verify(dao, times(2)).findPasswordHash("trainee", TRAINEE);
        verify(dao).findPasswordHash("trainer", TRAINER);
        verifyNoMoreInteractions(dao);
        verifyNoInteractions(trainees, trainers, trainings);
    }

    @Test
    void resolvesEachRoleByAuthenticatedUsername() {
        authenticateBoth();
        var trainee = new ProfileView<>(new Trainee(), List.of(new Trainer()));
        var trainer = new ProfileView<>(new Trainer(), List.of(new Trainee()));
        when(dao.traineeProfile("trainee")).thenReturn(trainee);
        when(dao.trainerProfile("trainer")).thenReturn(trainer);
        assertTrue(service.matches(TRAINEE_CREDENTIALS, TRAINEE));
        assertSame(trainee, service.traineeProfile(TRAINEE_CREDENTIALS));
        assertSame(trainer, service.trainerProfile(TRAINER_CREDENTIALS));
    }

    @Test
    void changesPasswordUsingHashAndReportsConcurrentChange() {
        authenticateBoth();
        when(encoder.encode("replacement")).thenReturn("newHash");
        when(dao.replacePassword("trainee", "hash", "newHash")).thenReturn(true, false);

        assertThrows(IllegalArgumentException.class,
                () -> service.changePassword(TRAINEE_CREDENTIALS, TRAINEE, " "));
        service.changePassword(TRAINEE_CREDENTIALS, TRAINEE, "replacement");
        assertThrows(IllegalStateException.class,
                () -> service.changePassword(TRAINEE_CREDENTIALS, TRAINEE, "replacement"));
        verify(dao, times(2)).replacePassword("trainee", "hash", "newHash");
    }

    @Test
    void updatesOnlyAllowedTraineeFieldsOnAuthenticatedProfile() {
        authenticateBoth();
        var stored = new Trainee();
        stored.setUserId(42L);
        stored.setUsername("trainee");
        var assigned = new Trainer();
        when(dao.traineeProfile("trainee")).thenReturn(new ProfileView<>(stored, List.of(assigned)));
        when(trainees.update(stored)).thenReturn(stored);

        var update = new Trainee();
        assertThrows(IllegalArgumentException.class, () -> service.updateTrainee(TRAINEE_CREDENTIALS, update));
        update.setDateOfBirth(DATE);
        update.setFirstName("First");
        update.setLastName("Last");
        update.setAddress("Address");
        update.setActive(true);
        update.setUserId(99L);
        update.setPassword("ignored");
        var result = service.updateTrainee(TRAINEE_CREDENTIALS, update);

        assertEquals(42L, result.profile().getUserId());
        assertEquals("trainee", result.profile().getUsername());
        assertEquals("First", result.profile().getFirstName());
        assertEquals("Last", result.profile().getLastName());
        assertEquals("Address", result.profile().getAddress());
        assertEquals(DATE, result.profile().getDateOfBirth());
        assertTrue(result.profile().isActive());
        assertNull(result.profile().getPassword());
        assertEquals(List.of(assigned), result.assignments());
    }

    @Test
    void updatesTrainerWithoutChangingSpecialization() {
        authenticateBoth();
        var stored = new Trainer();
        var specialization = new TrainingType();
        stored.setSpecialization(specialization);
        when(dao.trainerProfile("trainer")).thenReturn(new ProfileView<>(stored, List.of()));
        when(trainers.update(stored)).thenReturn(stored);

        assertThrows(IllegalArgumentException.class, () -> service.updateTrainer(TRAINER_CREDENTIALS, null));
        var update = new Trainer();
        update.setFirstName("First");
        update.setLastName("Last");
        update.setSpecialization(new TrainingType());
        update.setActive(true);
        var result = service.updateTrainer(TRAINER_CREDENTIALS, update);

        assertEquals("Last", result.profile().getLastName());
        assertTrue(result.profile().isActive());
        assertSame(specialization, result.profile().getSpecialization());
    }

    @Test
    void appliesStateChangesAndDeletesAuthenticatedTraineeOnly() {
        authenticateBoth();
        var profile = new Trainee();
        profile.setUserId(42L);
        when(dao.traineeProfile("trainee")).thenReturn(new ProfileView<>(profile, List.of()));
        service.changeActiveState(TRAINER_CREDENTIALS, TRAINER, false);
        service.deleteTrainee(TRAINEE_CREDENTIALS);
        verify(dao).changeActiveState("trainer", false);
        verify(trainees).deleteById(42L);
    }

    @Test
    void normalizesFiltersAndRejectsReversedRange() {
        authenticateBoth();
        assertThrows(IllegalArgumentException.class,
                () -> service.trainings(TRAINEE_CREDENTIALS, TRAINEE, DATE, DATE.minusDays(1), null, null));
        service.trainings(TRAINEE_CREDENTIALS, TRAINEE, DATE, DATE, " Jane ", "  ");
        verify(dao).trainings("trainee", TRAINEE, DATE, DATE, "Jane", null);
    }

    @Test
    void unrelatedCallerCannotCreateTraining() {
        assertThrows(SecurityException.class, () -> service.addTraining(new Credentials("other", "secret"),
                "trainee", "trainer", "Session", DATE, "yoga", 30));
        verifyNoInteractions(trainings);
        verifyNoInteractions(dao, encoder);
    }

    @Test
    void trainingUsesResolvedIds() {
        authenticateBoth();
        var trainee = new Trainee();
        trainee.setUserId(42L);
        var trainer = new Trainer();
        trainer.setUserId(56L);
        when(dao.traineeProfile("trainee")).thenReturn(new ProfileView<>(trainee, List.of()));
        when(dao.trainerProfile("trainer")).thenReturn(new ProfileView<>(trainer, List.of()));

        service.addTraining(TRAINER_CREDENTIALS, "trainee", "trainer", "Session", DATE, "yoga", 30);
        var input = ArgumentCaptor.forClass(Training.class);
        verify(trainings).create(input.capture());
        assertEquals(42L, input.getValue().getTraineeId());
        assertEquals(56L, input.getValue().getTrainerId());
        assertEquals("yoga", input.getValue().getType().getName());
        assertEquals("Session", input.getValue().getName());
        assertEquals(DATE, input.getValue().getDate());
        assertEquals(30, input.getValue().getDurationMinutes());
    }

    @Test
    void normalizesAssignmentsBeforeWritingAndFindsUnassignedTrainers() {
        authenticateBoth();
        var available = List.of(new Trainer());
        when(dao.unassignedTrainers("trainee")).thenReturn(available);
        assertSame(available, service.unassignedTrainers(TRAINEE_CREDENTIALS));
        assertThrows(IllegalArgumentException.class, () -> service.replaceTrainers(TRAINEE_CREDENTIALS, null));
        assertThrows(IllegalArgumentException.class, () -> service.replaceTrainers(TRAINEE_CREDENTIALS, List.of(" ")));
        service.replaceTrainers(TRAINEE_CREDENTIALS, List.of("one", "one", "two"));
        verify(dao).replaceTrainers("trainee", Set.of("one", "two"));
    }

    private void authenticateBoth() {
        when(dao.findPasswordHash("trainee", TRAINEE)).thenReturn(Optional.of("hash"));
        when(dao.findPasswordHash("trainer", TRAINER)).thenReturn(Optional.of("hash"));
        when(encoder.matches("secret", "hash")).thenReturn(true);
    }
}
