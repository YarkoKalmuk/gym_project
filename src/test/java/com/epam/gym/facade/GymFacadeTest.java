package com.epam.gym.facade;

import com.epam.gym.model.Credentials;
import com.epam.gym.model.dto.TraineeProfileResponse;
import com.epam.gym.model.dto.TrainerProfileResponse;
import com.epam.gym.model.dto.TrainingResponse;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.model.dto.TraineeSummaryResponse;
import com.epam.gym.model.dto.TrainerSummaryResponse;
import com.epam.gym.model.TrainingInfo;
import com.epam.gym.service.AccountService;
import com.epam.gym.service.TraineeService;
import com.epam.gym.service.TrainerService;
import com.epam.gym.service.TrainingService;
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
        when(traineeService.register(trainee)).thenReturn(CREDENTIALS);
        when(trainerService.register(trainer)).thenReturn(CREDENTIALS);
        when(accounts.matches(CREDENTIALS, TRAINEE)).thenReturn(true);
        assertSame(CREDENTIALS, facade.createTrainee(trainee));
        assertSame(CREDENTIALS, facade.createTrainer(trainer));
        assertTrue(facade.matchesTrainee(CREDENTIALS));
        assertFalse(facade.matchesTrainer(CREDENTIALS));
        verify(accounts).matches(CREDENTIALS, TRAINER);
    }

    @Test
    void routesProfileActionsToCorrectRole() {
        var trainee = new TraineeUpdateRequest("T", "S", null, null, false);
        var trainer = new TrainerUpdateRequest("R", "S", false);
        var traineeView = new TraineeProfileResponse("user", "T", "S", null, null, false, List.of());
        var trainerView = new TrainerProfileResponse("user", "R", "S", "yoga", false, List.of());
        when(traineeService.profileView(CREDENTIALS)).thenReturn(traineeView);
        when(trainerService.profileView(CREDENTIALS)).thenReturn(trainerView);
        when(traineeService.updateProfile(CREDENTIALS, trainee)).thenReturn(traineeView);
        when(trainerService.updateProfile(CREDENTIALS, trainer)).thenReturn(trainerView);

        assertSame(traineeView, facade.findTraineeByUsername(CREDENTIALS));
        assertSame(trainerView, facade.findTrainerByUsername(CREDENTIALS));
        assertSame(traineeView, facade.updateTrainee(CREDENTIALS, trainee));
        assertSame(trainerView, facade.updateTrainer(CREDENTIALS, trainer));
        facade.changeTraineePassword(CREDENTIALS, "new");
        facade.changeTrainerPassword(CREDENTIALS, "new");
        facade.setTraineeActive(CREDENTIALS, true);
        facade.setTrainerActive(CREDENTIALS, false);
        facade.deleteTraineeByUsername(CREDENTIALS);

        verify(accounts).changePassword(CREDENTIALS, TRAINEE, "new");
        verify(accounts).changePassword(CREDENTIALS, TRAINER, "new");
        verify(accounts).changeActiveState(CREDENTIALS, TRAINEE, true);
        verify(accounts).changeActiveState(CREDENTIALS, TRAINER, false);
        verify(traineeService).deleteTrainee(CREDENTIALS);
    }

    @Test
    void passesFiltersAndAssignmentInputsThrough() {
        var date = LocalDate.of(2026, 1, 15);
        var history = List.of(new TrainingResponse("Session", date, "yoga", 30, "Trainer"));
        var trainers = List.of(new TrainerSummaryResponse("user", "T", "S", "yoga"));
        var requested = List.of("trainer");
        var training = new TrainingInfo(1L);
        when(trainingService.trainingViews(CREDENTIALS, TRAINEE, date, date, "Trainer", "yoga")).thenReturn(history);
        when(trainingService.trainingViews(CREDENTIALS, TRAINER, date, date, "Trainee", null)).thenReturn(history);
        when(trainingService.addTrainingView(CREDENTIALS, "trainee", "trainer", "Session", date, "yoga", 30))
                .thenReturn(training);
        when(traineeService.unassignedTrainerViews(CREDENTIALS)).thenReturn(trainers);
        when(traineeService.replaceTrainerViews(CREDENTIALS, requested)).thenReturn(trainers);

        assertSame(history, facade.findTraineeTrainings(CREDENTIALS, date, date, "Trainer", "yoga"));
        assertSame(history, facade.findTrainerTrainings(CREDENTIALS, date, date, "Trainee"));
        assertSame(training, facade.addTraining(CREDENTIALS, "trainee", "trainer", "Session", date, "yoga", 30));
        assertSame(trainers, facade.findUnassignedTrainers(CREDENTIALS));
        assertSame(trainers, facade.replaceTraineeTrainers(CREDENTIALS, requested));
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
