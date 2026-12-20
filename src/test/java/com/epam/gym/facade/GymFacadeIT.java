package com.epam.gym.facade;

import com.epam.gym.config.AppConfig;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.model.dto.TraineeSummaryResponse;
import com.epam.gym.model.dto.TrainerSummaryResponse;
import com.epam.gym.model.dto.TrainingResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class GymFacadeIT {
    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);

    private AnnotationConfigApplicationContext context;
    private GymFacade gym;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(AppConfig.class);
        gym = context.getBean(GymFacade.class);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void registrationPreventsAnAccountFromRegisteringInBothRoles() {
        var trainee = registerTrainee("John");
        assertThrows(IllegalArgumentException.class, () -> registerTrainer("John", true));
        var trainer = registerTrainer("Jane", true);

        assertEquals("John.Smith", trainee.username());
        assertEquals("Jane.Smith", trainer.username());
    }

    @Test
    void registrationReturnsUsablePasswordsAndProfileReadsHideThem() {
        var trainee = registerTrainee("John");
        var trainer = registerTrainer("Jane", true);

        assertEquals(10, trainee.password().length());
        assertEquals(10, trainer.password().length());
        assertTrue(gym.matchesTrainee(trainee));
        assertTrue(gym.matchesTrainer(trainer));
        assertEquals(trainee.username(), gym.findTraineeByUsername(trainee).username());
        assertEquals(trainer.username(), gym.findTrainerByUsername(trainer).username());
    }

    @Test
    void allocatesUniqueUsernamesDuringConcurrentSameRoleRegistration() throws Exception {
        var start = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var trainee = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return registerTrainee("Concurrent");
            });
            var anotherTrainee = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return registerTrainee("Concurrent");
            });

            var traineeCredentials = trainee.get(10, TimeUnit.SECONDS);
            var anotherCredentials = anotherTrainee.get(10, TimeUnit.SECONDS);
            assertEquals(Set.of("Concurrent.Smith", "Concurrent.Smith1"),
                    Set.of(traineeCredentials.username(), anotherCredentials.username()));
            assertTrue(gym.matchesTrainee(traineeCredentials));
            assertTrue(gym.matchesTrainee(anotherCredentials));
        }
    }

    @Test
    void rejectsInvalidRegistration() {
        assertThrows(IllegalArgumentException.class,
                () -> gym.createTrainee(new TraineeRegistrationRequest(null, null, null, null)));
        var invalidTrainer = new TrainerRegistrationRequest("John", "Smith", "unknown");
        assertThrows(IllegalArgumentException.class, () -> gym.createTrainer(invalidTrainer));
    }

    @Test
    void rejectsWrongPasswordUnknownUsernameAndWrongRole() {
        var trainee = registerTrainee("John");
        var wrong = new Credentials(trainee.username(), "wrong");

        assertFalse(gym.matchesTrainee(wrong));
        assertFalse(gym.matchesTrainee(new Credentials("missing", "wrong")));
        assertFalse(gym.matchesTrainer(trainee));
        assertFalse(gym.matchesTrainee(null));
    }

    @Test
    void profileActionsRequireValidCredentialsForTheRequestedRole() {
        var trainee = registerTrainee("John");
        var wrong = new Credentials(trainee.username(), "wrong");

        assertThrows(SecurityException.class, () -> gym.findTraineeByUsername(wrong));
        assertThrows(SecurityException.class, () -> gym.findTrainerByUsername(trainee));
        assertThrows(SecurityException.class, () -> gym.deleteTraineeByUsername(wrong));
        assertThrows(SecurityException.class, () -> gym.changeTraineePassword(wrong, "replacement"));
        assertThrows(SecurityException.class, () -> gym.updateTrainee(wrong,
                new TraineeUpdateRequest("Changed", "Smith", null, null, true)));
        assertEquals("John", gym.findTraineeByUsername(trainee).firstName());
        assertTrue(gym.matchesTrainee(trainee));
    }

    @Test
    void trainingHistoryAndAssignmentsRequireValidCredentials() {
        var trainee = registerTrainee("John");
        var wrong = new Credentials(trainee.username(), "wrong");

        assertThrows(SecurityException.class, () -> gym.findUnassignedTrainers(wrong));
        assertThrows(SecurityException.class, () -> gym.replaceTraineeTrainers(wrong, List.of()));
        assertThrows(SecurityException.class, () -> gym.findTraineeTrainings(wrong, null, null, null, null));
    }

    @Test
    void changesPasswordsForBothRoles() {
        var trainee = registerTrainee("John");
        var trainer = registerTrainer("Jane", true);
        assertThrows(IllegalArgumentException.class, () -> gym.changeTraineePassword(trainee, " "));

        gym.changeTraineePassword(trainee, "trainee replacement");
        gym.changeTrainerPassword(trainer, "trainer replacement");

        assertFalse(gym.matchesTrainee(trainee));
        assertFalse(gym.matchesTrainer(trainer));
        assertTrue(gym.matchesTrainee(new Credentials(trainee.username(), "trainee replacement")));
        assertTrue(gym.matchesTrainer(new Credentials(trainer.username(), "trainer replacement")));
    }

    @Test
    void updatesTraineeDetailsAndPreservesIdentity() {
        var trainee = registerTrainee("John");

        var traineeUpdate = new TraineeUpdateRequest("Updated", "Smith", DATE.minusYears(25), null, false);
        gym.updateTrainee(trainee, traineeUpdate);
        assertEquals("Updated", gym.findTraineeByUsername(trainee).firstName());
        gym.updateTrainee(trainee, new TraineeUpdateRequest("Updated", "Smith", DATE.minusYears(25), "Updated address", false));

        var savedTrainee = gym.findTraineeByUsername(trainee);
        assertEquals("Updated", savedTrainee.firstName());
        assertEquals("Updated address", savedTrainee.address());
        assertEquals(DATE.minusYears(25), savedTrainee.dateOfBirth());
        assertEquals(trainee.username(), savedTrainee.username());
    }

    @Test
    void updatesTrainerNameAndPreservesSpecializationAndIdentity() {
        var trainer = registerTrainer("Jane", true);
        var trainerUpdate = new TrainerUpdateRequest("Updated", "Smith", false);
        var response = gym.updateTrainer(trainer, trainerUpdate);
        assertEquals("Updated", response.firstName());
        assertEquals("yoga", response.specialization());

        var savedTrainer = gym.findTrainerByUsername(trainer);
        assertEquals("Updated", savedTrainer.firstName());
        assertEquals("yoga", savedTrainer.specialization());
        assertEquals(trainer.username(), savedTrainer.username());
    }

    @Test
    void activeStateChangesRejectRepeatedRequestsAndAllowReactivation() {
        var trainee = registerTrainee("John");
        var trainer = registerTrainer("Jane", true);

        gym.setTraineeActive(trainee, false);
        gym.setTrainerActive(trainer, false);
        assertFalse(gym.findTraineeByUsername(trainee).active());
        assertFalse(gym.findTrainerByUsername(trainer).active());
        assertThrows(IllegalStateException.class, () -> gym.setTraineeActive(trainee, false));
        assertThrows(IllegalStateException.class, () -> gym.setTrainerActive(trainer, false));

        gym.setTraineeActive(trainee, true);
        gym.setTrainerActive(trainer, true);
        assertTrue(gym.findTraineeByUsername(trainee).active());
        assertTrue(gym.findTrainerByUsername(trainer).active());
    }

    @Test
    void filtersTrainingHistoryByOwnerDateNameAndType() {
        var trainee = registerTrainee("John");
        var other = registerTrainee("Other");
        var trainer = registerTrainer("Jane", true);
        var otherTrainer = registerTrainer("Different", true);
        gym.addTraining(trainee, trainee.username(), trainer.username(), "Start", DATE, "yoga", 30);
        gym.addTraining(trainer, trainee.username(), trainer.username(), "End", DATE.plusDays(1), "yoga", 40);
        gym.addTraining(trainee, trainee.username(), trainer.username(), "Earlier", DATE.minusDays(1), "yoga", 30);
        gym.addTraining(trainee, trainee.username(), trainer.username(), "Fitness", DATE, "fitness", 60);
        gym.addTraining(trainee, trainee.username(), otherTrainer.username(), "Other trainer", DATE, "yoga", 30);
        gym.addTraining(other, other.username(), trainer.username(), "Other trainee", DATE, "yoga", 30);

        var traineeResults = gym.findTraineeTrainings(trainee, DATE, DATE.plusDays(1), "JANE", " YOGA ");
        assertEquals(List.of("Start", "End"), traineeResults.stream().map(TrainingResponse::trainingName).toList());
        assertEquals("Jane Smith", traineeResults.getFirst().counterpartName());
        assertEquals(30, traineeResults.getFirst().trainingDuration());
        var trainerResults = gym.findTrainerTrainings(trainer, DATE, DATE, "John Smith");
        assertEquals(List.of("Start", "Fitness"), trainerResults.stream().map(TrainingResponse::trainingName).toList());
        assertEquals(5, gym.findTraineeTrainings(trainee, null, null, null, null).size());
        assertEquals(5, gym.findTrainerTrainings(trainer, null, null, "  ").size());
        assertTrue(gym.findTraineeTrainings(other, DATE.plusDays(1), null, null, null).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> gym.findTrainerTrainings(trainer, DATE.plusDays(1), DATE, null));
    }

    @Test
    void rejectsInvalidTrainingAndUnrelatedCaller() {
        var trainee = registerTrainee("John");
        var unrelated = registerTrainee("Other");
        var trainer = registerTrainer("Jane", true);
        assertThrows(SecurityException.class, () -> gym.addTraining(unrelated, trainee.username(),
                trainer.username(), "Training", DATE, "yoga", 30));
        assertThrows(IllegalArgumentException.class, () -> gym.addTraining(trainee, trainee.username(),
                trainer.username(), "", DATE, "yoga", 0));
        assertThrows(NoSuchElementException.class, () -> gym.addTraining(trainee, trainee.username(),
                "unknown", "Training", DATE, "yoga", 30));
        assertTrue(gym.findTraineeTrainings(trainee, null, null, null, null).isEmpty());
    }

    @Test
    void deduplicatesAssignmentsAndShowsThemFromBothProfiles() {
        var trainee = registerTrainee("John");
        var other = registerTrainee("Other");
        var trainer = registerTrainer("Jane", true);
        registerTrainer("Inactive", false);
        gym.replaceTraineeTrainers(other, List.of(trainer.username()));

        var unassigned = gym.findUnassignedTrainers(trainee);
        assertEquals(List.of(trainer.username()), usernames(unassigned));
        assertEquals("yoga", unassigned.getFirst().specialization());
        assertEquals(List.of(trainer.username()), usernames(gym.replaceTraineeTrainers(
                trainee, List.of(trainer.username(), trainer.username()))));
        assertTrue(gym.findUnassignedTrainers(trainee).isEmpty());
        assertEquals(List.of(trainee.username(), other.username()),
                usernames(gym.findTrainerByUsername(trainer).trainees()));
        assertEquals(List.of(trainer.username()), usernames(gym.findTraineeByUsername(trainee).trainers()));
        assertEquals("yoga", gym.findTraineeByUsername(trainee).trainers().getFirst().specialization());
    }

    @Test
    void unknownTrainerLeavesExistingAssignmentsIntact() {
        var trainee = registerTrainee("John");
        var trainer = registerTrainer("Jane", true);
        var replacement = registerTrainer("Replacement", true);
        gym.replaceTraineeTrainers(trainee, List.of(trainer.username()));

        assertThrows(NoSuchElementException.class,
                () -> gym.replaceTraineeTrainers(trainee, List.of(replacement.username(), "missing")));
        assertEquals(List.of(trainer.username()), usernames(gym.findTraineeByUsername(trainee).trainers()));
    }

    @Test
    void clearingAssignmentsPreservesTrainingHistoryAndOtherTraineesAssignments() {
        var trainee = registerTrainee("John");
        var other = registerTrainee("Other");
        var trainer = registerTrainer("Jane", true);
        gym.replaceTraineeTrainers(trainee, List.of(trainer.username()));
        gym.replaceTraineeTrainers(other, List.of(trainer.username()));
        gym.addTraining(trainee, trainee.username(), trainer.username(), "Training", DATE, "yoga", 30);
        assertTrue(gym.replaceTraineeTrainers(trainee, List.of()).isEmpty());
        assertEquals(List.of(trainer.username()), usernames(gym.findUnassignedTrainers(trainee)));
        assertEquals(1, gym.findTraineeTrainings(trainee, null, null, null, null).size());
        assertEquals(List.of(other.username()), usernames(gym.findTrainerByUsername(trainer).trainees()));
    }

    private Credentials registerTrainee(String firstName) {
        var credentials = gym.createTrainee(new TraineeRegistrationRequest(firstName, "Smith", null, null));
        gym.setTraineeActive(credentials, true);
        return credentials;
    }

    private Credentials registerTrainer(String firstName, boolean active) {
        var credentials = gym.createTrainer(new TrainerRegistrationRequest(firstName, "Smith", "yoga"));
        if (active) {
            gym.setTrainerActive(credentials, true);
        }
        return credentials;
    }

    private static List<String> usernames(List<?> profiles) {
        return profiles.stream().map(profile -> switch (profile) {
            case TraineeSummaryResponse trainee -> trainee.username();
            case TrainerSummaryResponse trainer -> trainer.username();
            default -> throw new IllegalArgumentException("Unexpected profile");
        }).toList();
    }
}
