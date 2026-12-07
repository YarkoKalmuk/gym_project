package com.epam.gym.facade;

import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.model.TrainingView;
import com.epam.gym.service.AccountService;
import com.epam.gym.service.TraineeService;
import com.epam.gym.service.TrainerService;
import com.epam.gym.service.TrainingService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static com.epam.gym.repository.Role.TRAINEE;
import static com.epam.gym.repository.Role.TRAINER;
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
    void routesRegistrationAndRoleMatching() {
        var trainee = new Trainee();
        var trainer = new Trainer();
        when(traineeService.create(trainee)).thenReturn(trainee);
        when(trainerService.create(trainer)).thenReturn(trainer);
        when(accounts.matches(CREDENTIALS, TRAINEE)).thenReturn(true);
        assertSame(trainee, facade.createTrainee(trainee));
        assertSame(trainer, facade.createTrainer(trainer));
        assertTrue(facade.matchesTrainee(CREDENTIALS));
        assertFalse(facade.matchesTrainer(CREDENTIALS));
        verify(accounts).matches(CREDENTIALS, TRAINER);
    }

    @Test
    void routesProfileActionsToCorrectRole() {
        var trainee = new Trainee();
        var trainer = new Trainer();
        var traineeView = new ProfileView<Trainee, Trainer>(trainee, List.of());
        var trainerView = new ProfileView<Trainer, Trainee>(trainer, List.of());
        when(traineeService.traineeProfile(CREDENTIALS)).thenReturn(traineeView);
        when(trainerService.trainerProfile(CREDENTIALS)).thenReturn(trainerView);
        when(traineeService.updateTrainee(CREDENTIALS, trainee)).thenReturn(traineeView);
        when(trainerService.updateTrainer(CREDENTIALS, trainer)).thenReturn(trainerView);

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
        var history = List.of(new TrainingView(1L, "Session", "yoga", date, 30, "Trainee", "Trainer"));
        var trainers = List.of(new Trainer());
        var requested = List.of("trainer");
        var training = new Training();
        when(trainingService.trainings(CREDENTIALS, TRAINEE, date, date, "Trainer", "yoga")).thenReturn(history);
        when(trainingService.trainings(CREDENTIALS, TRAINER, date, date, "Trainee", null)).thenReturn(history);
        when(trainingService.addTraining(CREDENTIALS, "trainee", "trainer", "Session", date, "yoga", 30))
                .thenReturn(training);
        when(traineeService.unassignedTrainers(CREDENTIALS)).thenReturn(trainers);
        when(traineeService.replaceTrainers(CREDENTIALS, requested)).thenReturn(trainers);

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
