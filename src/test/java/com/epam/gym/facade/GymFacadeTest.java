package com.epam.gym.facade;

import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.model.TrainingView;
import com.epam.gym.service.GymOperations;
import com.epam.gym.service.GymRegistration;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static com.epam.gym.dao.GymOperationsDao.Role.TRAINEE;
import static com.epam.gym.dao.GymOperationsDao.Role.TRAINER;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GymFacadeTest {
    private static final Credentials CREDENTIALS = new Credentials("user", "secret");
    private final GymRegistration registration = mock(GymRegistration.class);
    private final GymOperations operations = mock(GymOperations.class);
    private final GymFacade facade = new GymFacade(registration, operations);

    @Test
    void routesRegistrationAndRoleMatching() {
        var trainee = new Trainee();
        var trainer = new Trainer();
        when(registration.createTrainee(trainee)).thenReturn(trainee);
        when(registration.createTrainer(trainer)).thenReturn(trainer);
        when(operations.matches(CREDENTIALS, TRAINEE)).thenReturn(true);
        assertSame(trainee, facade.createTrainee(trainee));
        assertSame(trainer, facade.createTrainer(trainer));
        assertTrue(facade.matchesTrainee(CREDENTIALS));
        assertFalse(facade.matchesTrainer(CREDENTIALS));
        verify(operations).matches(CREDENTIALS, TRAINER);
    }

    @Test
    void routesProfileActionsToCorrectRole() {
        var trainee = new Trainee();
        var trainer = new Trainer();
        var traineeView = new ProfileView<Trainee, Trainer>(trainee, List.of());
        var trainerView = new ProfileView<Trainer, Trainee>(trainer, List.of());
        when(operations.traineeProfile(CREDENTIALS)).thenReturn(traineeView);
        when(operations.trainerProfile(CREDENTIALS)).thenReturn(trainerView);
        when(operations.updateTrainee(CREDENTIALS, trainee)).thenReturn(traineeView);
        when(operations.updateTrainer(CREDENTIALS, trainer)).thenReturn(trainerView);

        assertSame(traineeView, facade.findTraineeByUsername(CREDENTIALS));
        assertSame(trainerView, facade.findTrainerByUsername(CREDENTIALS));
        assertSame(traineeView, facade.updateTrainee(CREDENTIALS, trainee));
        assertSame(trainerView, facade.updateTrainer(CREDENTIALS, trainer));
        facade.changeTraineePassword(CREDENTIALS, "new");
        facade.changeTrainerPassword(CREDENTIALS, "new");
        facade.setTraineeActive(CREDENTIALS, true);
        facade.setTrainerActive(CREDENTIALS, false);
        facade.deleteTraineeByUsername(CREDENTIALS);

        verify(operations).changePassword(CREDENTIALS, TRAINEE, "new");
        verify(operations).changePassword(CREDENTIALS, TRAINER, "new");
        verify(operations).changeActiveState(CREDENTIALS, TRAINEE, true);
        verify(operations).changeActiveState(CREDENTIALS, TRAINER, false);
        verify(operations).deleteTrainee(CREDENTIALS);
    }

    @Test
    void passesFiltersAndAssignmentInputsThrough() {
        var date = LocalDate.of(2026, 1, 15);
        var history = List.of(new TrainingView(1L, "Session", "yoga", date, 30, "Trainee", "Trainer"));
        var trainers = List.of(new Trainer());
        var requested = List.of("trainer");
        var training = new Training();
        when(operations.trainings(CREDENTIALS, TRAINEE, date, date, "Trainer", "yoga")).thenReturn(history);
        when(operations.trainings(CREDENTIALS, TRAINER, date, date, "Trainee", null)).thenReturn(history);
        when(operations.addTraining(CREDENTIALS, "trainee", "trainer", "Session", date, "yoga", 30))
                .thenReturn(training);
        when(operations.unassignedTrainers(CREDENTIALS)).thenReturn(trainers);
        when(operations.replaceTrainers(CREDENTIALS, requested)).thenReturn(trainers);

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
