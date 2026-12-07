package com.epam.gym.service;

import com.epam.gym.repository.UserAccountRepository;
import com.epam.gym.repository.TraineeRepository;
import com.epam.gym.repository.TrainerRepository;
import com.epam.gym.repository.TrainingRepository;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.entity.TrainingType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.epam.gym.repository.Role.TRAINEE;
import static com.epam.gym.repository.Role.TRAINER;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthenticatedServicesTest {
    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);
    private static final Credentials TRAINEE_CREDENTIALS = new Credentials("trainee", "secret");
    private static final Credentials TRAINER_CREDENTIALS = new Credentials("trainer", "secret");
    private final UserAccountRepository dao = mock(UserAccountRepository.class);
    private final TraineeRepository trainees = mock(TraineeRepository.class);
    private final TrainerRepository trainers = mock(TrainerRepository.class);
    private final TrainingRepository trainings = mock(TrainingRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AccountService accounts = new AccountService(dao, encoder);
    private final CredentialGenerator credentials = new CredentialGenerator(dao);
    private final TraineeService traineeService = new TraineeService(trainees, credentials, accounts, trainers);
    private final TrainerService trainerService = new TrainerService(trainers, credentials, accounts);
    private final TrainingService trainingService = new TrainingService(trainings, accounts, trainees, trainers);

    @Test
    void rejectsBlankCredentialsBeforeAccessingStorage() {
        assertFalse(accounts.matches(null, TRAINEE));
        assertFalse(accounts.matches(new Credentials(" ", "secret"), TRAINEE));
        assertFalse(accounts.matches(new Credentials("trainee", ""), TRAINEE));
        verifyNoInteractions(dao, encoder);
    }

    @Test
    void rejectedAuthenticationPreventsProtectedReadsAndWrites() {
        assertThrows(SecurityException.class, () -> traineeService.traineeProfile(TRAINEE_CREDENTIALS));
        assertThrows(SecurityException.class, () -> traineeService.deleteTrainee(TRAINEE_CREDENTIALS));
        assertThrows(SecurityException.class, () -> trainerService.trainerProfile(TRAINER_CREDENTIALS));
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
        when(trainees.requireByUsername("trainee")).thenReturn(trainee.profile());
        when(trainees.assignedTrainers(null)).thenReturn(trainee.assignments());
        when(trainers.requireByUsername("trainer")).thenReturn(trainer.profile());
        when(trainers.assignedTrainees(null)).thenReturn(trainer.assignments());
        assertTrue(accounts.matches(TRAINEE_CREDENTIALS, TRAINEE));
        assertEquals(trainee, traineeService.traineeProfile(TRAINEE_CREDENTIALS));
        assertEquals(trainer, trainerService.trainerProfile(TRAINER_CREDENTIALS));
    }

    @Test
    void changesPasswordUsingHashAndReportsConcurrentChange() {
        authenticateBoth();
        when(encoder.encode("replacement")).thenReturn("newHash");
        when(dao.replacePassword("trainee", "hash", "newHash")).thenReturn(true, false);

        assertThrows(IllegalArgumentException.class,
                () -> accounts.changePassword(TRAINEE_CREDENTIALS, TRAINEE, " "));
        accounts.changePassword(TRAINEE_CREDENTIALS, TRAINEE, "replacement");
        assertThrows(IllegalStateException.class,
                () -> accounts.changePassword(TRAINEE_CREDENTIALS, TRAINEE, "replacement"));
        verify(dao, times(2)).replacePassword("trainee", "hash", "newHash");
    }

    @Test
    void updatesOnlyAllowedTraineeFieldsOnAuthenticatedProfile() {
        authenticateBoth();
        var stored = new Trainee();
        stored.setUserId(42L);
        stored.setUsername("trainee");
        var assigned = new Trainer();
        when(trainees.requireByUsername("trainee")).thenReturn(stored);
        when(trainees.assignedTrainers(42L)).thenReturn(List.of(assigned));
        when(trainees.update(stored)).thenReturn(stored);

        var update = new Trainee();
        assertThrows(IllegalArgumentException.class, () -> traineeService.updateTrainee(TRAINEE_CREDENTIALS, update));
        update.setDateOfBirth(DATE);
        update.setFirstName("First");
        update.setLastName("Last");
        update.setAddress("Address");
        update.setActive(true);
        update.setUserId(99L);
        update.setPassword("ignored");
        var result = traineeService.updateTrainee(TRAINEE_CREDENTIALS, update);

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
        when(trainers.requireByUsername("trainer")).thenReturn(stored);
        when(trainers.update(stored)).thenReturn(stored);

        assertThrows(IllegalArgumentException.class, () -> trainerService.updateTrainer(TRAINER_CREDENTIALS, null));
        var update = new Trainer();
        update.setFirstName("First");
        update.setLastName("Last");
        update.setSpecialization(new TrainingType());
        update.setActive(true);
        var result = trainerService.updateTrainer(TRAINER_CREDENTIALS, update);

        assertEquals("Last", result.profile().getLastName());
        assertTrue(result.profile().isActive());
        assertSame(specialization, result.profile().getSpecialization());
    }

    @Test
    void appliesStateChangesAndDeletesAuthenticatedTraineeOnly() {
        authenticateBoth();
        var profile = new Trainee();
        profile.setUserId(42L);
        when(trainees.requireByUsername("trainee")).thenReturn(profile);
        accounts.changeActiveState(TRAINER_CREDENTIALS, TRAINER, false);
        traineeService.deleteTrainee(TRAINEE_CREDENTIALS);
        verify(dao).changeActiveState("trainer", false);
        verify(trainees).deleteById(42L);
    }

    @Test
    void normalizesFiltersAndRejectsReversedRange() {
        authenticateBoth();
        assertThrows(IllegalArgumentException.class,
                () -> trainingService.trainings(TRAINEE_CREDENTIALS, TRAINEE, DATE, DATE.minusDays(1), null, null));
        trainingService.trainings(TRAINEE_CREDENTIALS, TRAINEE, DATE, DATE, " Jane ", "  ");
        verify(trainings).trainings("trainee", TRAINEE, DATE, DATE, "Jane", null);
    }

    @Test
    void unrelatedCallerCannotCreateTraining() {
        assertThrows(SecurityException.class, () -> trainingService.addTraining(new Credentials("other", "secret"),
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
        when(trainees.requireByUsername("trainee")).thenReturn(trainee);
        when(trainers.requireByUsername("trainer")).thenReturn(trainer);

        trainingService.addTraining(TRAINER_CREDENTIALS, "trainee", "trainer", "Session", DATE, "yoga", 30);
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
        var trainee = new Trainee();
        trainee.setUserId(42L);
        var one = new Trainer();
        var two = new Trainer();
        when(trainees.requireByUsername("trainee")).thenReturn(trainee);
        when(trainers.unassignedTrainers(42L)).thenReturn(available);
        when(trainers.requireByUsername("one")).thenReturn(one);
        when(trainers.requireByUsername("two")).thenReturn(two);
        assertSame(available, traineeService.unassignedTrainers(TRAINEE_CREDENTIALS));
        assertThrows(IllegalArgumentException.class, () -> traineeService.replaceTrainers(TRAINEE_CREDENTIALS, null));
        assertThrows(IllegalArgumentException.class, () -> traineeService.replaceTrainers(TRAINEE_CREDENTIALS, List.of(" ")));
        traineeService.replaceTrainers(TRAINEE_CREDENTIALS, List.of("one", "one", "two"));
        verify(trainers).requireByUsername("one");
        verify(trainers).requireByUsername("two");
        verify(trainees).replaceTrainers(eq(trainee), argThat(list -> Set.copyOf(list).equals(Set.of(one, two))));
    }

    private void authenticateBoth() {
        when(dao.findPasswordHash("trainee", TRAINEE)).thenReturn(Optional.of("hash"));
        when(dao.findPasswordHash("trainer", TRAINER)).thenReturn(Optional.of("hash"));
        when(encoder.matches("secret", "hash")).thenReturn(true);
    }
}
