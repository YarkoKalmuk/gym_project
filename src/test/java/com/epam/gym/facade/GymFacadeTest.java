package com.epam.gym.facade;

import com.epam.gym.model.Credentials;
import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.TrainingView;
import com.epam.gym.model.dto.TraineeProfileResponse;
import com.epam.gym.model.dto.TrainerProfileResponse;
import com.epam.gym.model.dto.TrainingResponse;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.model.dto.TrainerSummaryResponse;
import com.epam.gym.model.TrainingInfo;
import com.epam.gym.service.AccountService;
import com.epam.gym.service.TraineeService;
import com.epam.gym.service.TrainerService;
import com.epam.gym.service.TrainingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static com.epam.gym.model.Role.TRAINEE;
import static com.epam.gym.model.Role.TRAINER;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GymFacadeTest {
    private static final Credentials CREDENTIALS = new Credentials("user", "secret");
    private final TraineeService traineeService = mock(TraineeService.class);
    private final TrainerService trainerService = mock(TrainerService.class);
    private final TrainingService trainingService = mock(TrainingService.class);
    private final AccountService accounts = mock(AccountService.class);
    private final GymFacade facade = new GymFacade(traineeService, trainerService, trainingService, accounts);

    @BeforeEach
    void authenticate() {
        when(accounts.matches(CREDENTIALS, TRAINEE)).thenReturn(true);
        when(accounts.matches(CREDENTIALS, TRAINER)).thenReturn(true);
        when(accounts.matchesAny(CREDENTIALS)).thenReturn(true);
    }

    @Test
    void publicFacadeMethodsDoNotExposePersistenceEntities() {
        for (var method : GymFacade.class.getDeclaredMethods()) {
            if (java.lang.reflect.Modifier.isPublic(method.getModifiers())) {
                assertFalse(isEntityType(method.getGenericReturnType()), method.toString());
                assertTrue(Arrays.stream(method.getGenericParameterTypes()).noneMatch(GymFacadeTest::isEntityType),
                        method.toString());
            }
        }
    }

    private static boolean isEntityType(Type type) {
        if (type instanceof Class<?> value) {
            return value.getPackageName().equals("com.epam.gym.entity");
        }
        if (type instanceof ParameterizedType value) {
            return isEntityType(value.getRawType())
                    || Arrays.stream(value.getActualTypeArguments()).anyMatch(GymFacadeTest::isEntityType);
        }
        return false;
    }

    @Test
    void routesRegistrationAndRoleMatching() {
        var trainee = new TraineeRegistrationRequest("T", "S", null, null);
        var trainer = new TrainerRegistrationRequest("R", "S", "yoga");
        var createdTrainee = new Trainee();
        createdTrainee.setUsername(CREDENTIALS.username());
        createdTrainee.setPassword(CREDENTIALS.password());
        var createdTrainer = new Trainer();
        createdTrainer.setUsername(CREDENTIALS.username());
        createdTrainer.setPassword(CREDENTIALS.password());
        when(traineeService.create(any(Trainee.class))).thenReturn(createdTrainee);
        when(trainerService.create(any(Trainer.class))).thenReturn(createdTrainer);
        when(accounts.matches(CREDENTIALS, TRAINEE)).thenReturn(true);
        assertEquals(CREDENTIALS, facade.createTrainee(trainee));
        assertEquals(CREDENTIALS, facade.createTrainer(trainer));
        verify(traineeService).create(argThat(value -> value.getFirstName().equals("T")
                && value.getLastName().equals("S")));
        verify(trainerService).create(argThat(value -> value.getFirstName().equals("R")
                && value.getSpecialization().getName().equals("yoga")));
        assertTrue(facade.matchesTrainee(CREDENTIALS));
        assertTrue(facade.matchesTrainer(CREDENTIALS));
        verify(accounts).matches(CREDENTIALS, TRAINER);
    }

    @Test
    void routesProfileActionsToCorrectRole() {
        var trainee = new TraineeUpdateRequest("T", "S", null, null, false);
        var trainer = new TrainerUpdateRequest("R", "S", false);
        var traineeView = new TraineeProfileResponse("user", "T", "S", null, null, false, List.of());
        var trainerView = new TrainerProfileResponse("user", "R", "S", "yoga", false, List.of());
        var traineeEntity = new Trainee();
        traineeEntity.setUsername("user");
        traineeEntity.setFirstName("T");
        traineeEntity.setLastName("S");
        var trainerEntity = new Trainer();
        trainerEntity.setUsername("user");
        trainerEntity.setFirstName("R");
        trainerEntity.setLastName("S");
        var type = new TrainingType();
        type.setName("yoga");
        trainerEntity.setSpecialization(type);
        when(traineeService.traineeProfile(CREDENTIALS)).thenReturn(new ProfileView<>(traineeEntity, List.of()));
        when(trainerService.trainerProfile(CREDENTIALS)).thenReturn(new ProfileView<>(trainerEntity, List.of()));
        when(traineeService.updateTrainee(eq(CREDENTIALS), any(Trainee.class)))
                .thenReturn(new ProfileView<>(traineeEntity, List.of()));
        when(trainerService.updateTrainer(eq(CREDENTIALS), any(Trainer.class)))
                .thenReturn(new ProfileView<>(trainerEntity, List.of()));

        assertEquals(traineeView, facade.findTraineeByUsername(CREDENTIALS));
        assertEquals(trainerView, facade.findTrainerByUsername(CREDENTIALS));
        assertEquals(traineeView, facade.updateTrainee(CREDENTIALS, trainee));
        assertEquals(trainerView, facade.updateTrainer(CREDENTIALS, trainer));
        verify(traineeService).updateTrainee(eq(CREDENTIALS), argThat(value -> value.getFirstName().equals("T")
                && !value.isActive()));
        verify(trainerService).updateTrainer(eq(CREDENTIALS), argThat(value -> value.getFirstName().equals("R")
                && !value.isActive()));
        facade.changeTraineePassword(CREDENTIALS, "new");
        facade.changeTrainerPassword(CREDENTIALS, "new");
        facade.setTraineeActive(CREDENTIALS, true);
        facade.setTrainerActive(CREDENTIALS, false);
        facade.deleteTraineeByUsername(CREDENTIALS);

        verify(accounts).changePassword(CREDENTIALS, TRAINEE, "new");
        verify(accounts).changePassword(CREDENTIALS, TRAINER, "new");
        verify(accounts).changeActiveState(CREDENTIALS.username(), true);
        verify(accounts).changeActiveState(CREDENTIALS.username(), false);
        verify(traineeService).deleteTrainee(CREDENTIALS);
    }

    @Test
    void passesFiltersAndAssignmentInputsThrough() {
        var date = LocalDate.of(2026, 1, 15);
        var history = List.of(new TrainingView(1L, "Session", "yoga", date, 30, "Trainee", "Trainer"));
        var trainer = new Trainer();
        trainer.setUsername("user");
        trainer.setFirstName("T");
        trainer.setLastName("S");
        var type = new TrainingType();
        type.setName("yoga");
        trainer.setSpecialization(type);
        var trainers = List.of(new TrainerSummaryResponse("user", "T", "S", "yoga"));
        var requested = List.of("trainer");
        var training = new TrainingInfo(1L);
        when(trainingService.trainings(CREDENTIALS, TRAINEE, date, date, "Trainer", "yoga")).thenReturn(history);
        when(trainingService.trainings(CREDENTIALS, TRAINER, date, date, "Trainee", null)).thenReturn(history);
        when(trainingService.addTrainingView(CREDENTIALS, "user", "trainer", "Session", date, "yoga", 30))
                .thenReturn(training);
        when(traineeService.unassignedTrainers(CREDENTIALS)).thenReturn(List.of(trainer));
        when(traineeService.replaceTrainers(CREDENTIALS, requested)).thenReturn(List.of(trainer));

        assertEquals(List.of(new TrainingResponse("Session", date, "yoga", 30, "Trainer")),
                facade.findTraineeTrainings(CREDENTIALS, date, date, "Trainer", "yoga"));
        assertEquals(List.of(new TrainingResponse("Session", date, "yoga", 30, "Trainee")),
                facade.findTrainerTrainings(CREDENTIALS, date, date, "Trainee"));
        assertSame(training, facade.addTraining(CREDENTIALS, "user", "trainer", "Session", date, "yoga", 30));
        assertEquals(trainers, facade.findUnassignedTrainers(CREDENTIALS));
        assertEquals(trainers, facade.replaceTraineeTrainers(CREDENTIALS, requested));
    }

    @Test
    void directCallsRejectInvalidCredentialsBeforeBusinessOperations() {
        var wrong = new Credentials("user", "wrong");
        assertThrows(SecurityException.class, () -> facade.findTraineeByUsername(wrong));
        assertThrows(SecurityException.class, () -> facade.findTrainerByUsername(wrong));
        assertThrows(SecurityException.class, () -> facade.updateTrainee(wrong,
                new TraineeUpdateRequest("A", "B", null, null, true)));
        assertThrows(SecurityException.class, () -> facade.updateTrainer(wrong,
                new TrainerUpdateRequest("A", "B", true)));
        assertThrows(SecurityException.class, () -> facade.deleteTraineeByUsername(wrong));
        assertThrows(SecurityException.class, () -> facade.setTraineeActive(wrong, true));
        assertThrows(SecurityException.class, () -> facade.setTrainerActive(wrong, true));
        assertThrows(SecurityException.class, () -> facade.findUnassignedTrainers(wrong));
        assertThrows(SecurityException.class, () -> facade.replaceTraineeTrainers(wrong, List.of()));
        assertThrows(SecurityException.class, () -> facade.findTraineeTrainings(wrong, null, null, null, null));
        assertThrows(SecurityException.class, () -> facade.findTrainerTrainings(wrong, null, null, null));
        assertThrows(SecurityException.class, () -> facade.addTraining(wrong, "user", "trainer", "S",
                LocalDate.of(2026, 1, 1), "yoga", 30));
        assertThrows(SecurityException.class, () -> facade.trainingTypes(wrong));
        assertThrows(SecurityException.class, () -> facade.changePassword(wrong, "new"));
        assertThrows(SecurityException.class, () -> facade.changeTraineePassword(wrong, "new"));
        assertThrows(SecurityException.class, () -> facade.changeTrainerPassword(wrong, "new"));
        verifyNoInteractions(traineeService, trainerService, trainingService);
        verify(accounts, never()).changeActiveState(anyString(), anyBoolean());
        verify(accounts, never()).changePassword(any(), anyString());
        verify(accounts, never()).changePassword(any(), any(), anyString());
    }

    @Test
    void logsWriteSuccessOnlyAfterCommitAndOmitsCredentials() {
        var logger = Logger.getLogger(GymFacade.class.getName());
        var handler = mock(Handler.class);
        logger.addHandler(handler);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            facade.changeTraineePassword(CREDENTIALS, "new");
            verify(handler, never()).publish(any());
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
            verify(handler).publish(argThat(record -> safePasswordChangeMessage(record)));
        } finally {
            TransactionSynchronizationManager.clear();
            logger.removeHandler(handler);
        }
    }

    private static boolean safePasswordChangeMessage(LogRecord record) {
        return "Trainee password changed".equals(record.getMessage()) && record.getThrown() == null;
    }
}
