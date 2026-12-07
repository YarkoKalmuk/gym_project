package com.epam.gym.facade;

import com.epam.gym.config.AppConfig;
import com.epam.gym.model.Credentials;
import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.TrainingView;
import com.epam.gym.entity.User;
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
        assertNull(gym.findTraineeByUsername(trainee).profile().getPassword());
        assertNull(gym.findTrainerByUsername(trainer).profile().getPassword());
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
        assertThrows(IllegalArgumentException.class, () -> gym.createTrainee(new Trainee()));
        var invalidTrainer = new Trainer();
        invalidTrainer.setFirstName("John");
        invalidTrainer.setLastName("Smith");
        invalidTrainer.setSpecialization(type("unknown"));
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

        var traineeUpdate = new Trainee();
        traineeUpdate.setFirstName("Updated");
        traineeUpdate.setLastName("Smith");
        traineeUpdate.setDateOfBirth(DATE.minusYears(25));
        gym.updateTrainee(trainee, traineeUpdate);
        assertEquals("Updated", gym.findTraineeByUsername(trainee).profile().getFirstName());
        traineeUpdate.setAddress("Updated address");
        gym.updateTrainee(trainee, traineeUpdate);

        var savedTrainee = gym.findTraineeByUsername(trainee).profile();
        assertEquals("Updated", savedTrainee.getFirstName());
        assertEquals("Updated address", savedTrainee.getAddress());
        assertEquals(DATE.minusYears(25), savedTrainee.getDateOfBirth());
        assertEquals(trainee.username(), savedTrainee.getUsername());
    }

    @Test
    void updatesTrainerNameAndPreservesSpecializationAndIdentity() {
        var trainer = registerTrainer("Jane", true);
        var trainerUpdate = new Trainer();
        trainerUpdate.setFirstName("Updated");
        trainerUpdate.setLastName("Smith");
        trainerUpdate.setSpecialization(type("fitness"));
        gym.updateTrainer(trainer, trainerUpdate);

        var savedTrainer = gym.findTrainerByUsername(trainer).profile();
        assertEquals("Updated", savedTrainer.getFirstName());
        assertEquals("yoga", savedTrainer.getSpecialization().getName());
        assertEquals(trainer.username(), savedTrainer.getUsername());
    }

    @Test
    void activeStateChangesRejectRepeatedRequestsAndAllowReactivation() {
        var trainee = registerTrainee("John");
        var trainer = registerTrainer("Jane", true);

        gym.setTraineeActive(trainee, false);
        gym.setTrainerActive(trainer, false);
        assertFalse(gym.findTraineeByUsername(trainee).profile().isActive());
        assertFalse(gym.findTrainerByUsername(trainer).profile().isActive());
        assertThrows(IllegalStateException.class, () -> gym.setTraineeActive(trainee, false));
        assertThrows(IllegalStateException.class, () -> gym.setTrainerActive(trainer, false));

        gym.setTraineeActive(trainee, true);
        gym.setTrainerActive(trainer, true);
        assertTrue(gym.findTraineeByUsername(trainee).profile().isActive());
        assertTrue(gym.findTrainerByUsername(trainer).profile().isActive());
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
        assertEquals(List.of("Start", "End"), traineeResults.stream().map(TrainingView::name).toList());
        assertEquals("Jane Smith", traineeResults.getFirst().trainerName());
        assertEquals(30, traineeResults.getFirst().durationMinutes());
        var trainerResults = gym.findTrainerTrainings(trainer, DATE, DATE, "John Smith");
        assertEquals(List.of("Start", "Fitness"), trainerResults.stream().map(TrainingView::name).toList());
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

        assertEquals(List.of(trainer.username()), usernames(gym.findUnassignedTrainers(trainee)));
        assertEquals(List.of(trainer.username()), usernames(gym.replaceTraineeTrainers(
                trainee, List.of(trainer.username(), trainer.username()))));
        assertTrue(gym.findUnassignedTrainers(trainee).isEmpty());
        assertEquals(List.of(trainee.username(), other.username()),
                usernames(gym.findTrainerByUsername(trainer).assignments()));
        assertEquals(List.of(trainer.username()), usernames(gym.findTraineeByUsername(trainee).assignments()));
    }

    @Test
    void unknownTrainerLeavesExistingAssignmentsIntact() {
        var trainee = registerTrainee("John");
        var trainer = registerTrainer("Jane", true);
        var replacement = registerTrainer("Replacement", true);
        gym.replaceTraineeTrainers(trainee, List.of(trainer.username()));

        assertThrows(NoSuchElementException.class,
                () -> gym.replaceTraineeTrainers(trainee, List.of(replacement.username(), "missing")));
        assertEquals(List.of(trainer.username()), usernames(gym.findTraineeByUsername(trainee).assignments()));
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
        assertEquals(List.of(other.username()), usernames(gym.findTrainerByUsername(trainer).assignments()));
    }

    private Credentials registerTrainee(String firstName) {
        var trainee = new Trainee();
        trainee.setFirstName(firstName);
        trainee.setLastName("Smith");
        trainee.setActive(true);
        return credentials(gym.createTrainee(trainee));
    }

    private Credentials registerTrainer(String firstName, boolean active) {
        var trainer = new Trainer();
        trainer.setFirstName(firstName);
        trainer.setLastName("Smith");
        trainer.setSpecialization(type("yoga"));
        trainer.setActive(active);
        return credentials(gym.createTrainer(trainer));
    }

    private static TrainingType type(String name) {
        var type = new TrainingType();
        type.setName(name);
        return type;
    }

    private static Credentials credentials(User user) {
        return new Credentials(user.getUsername(), user.getPassword());
    }

    private static List<String> usernames(List<? extends User> profiles) {
        return profiles.stream().map(User::getUsername).toList();
    }
}
