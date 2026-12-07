package com.epam.gym;

import com.epam.gym.config.AppConfig;
import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.TrainingView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GymApplicationIT {
    @Test
    void startsAndClosesSpringContext() {
        assertDoesNotThrow(() -> GymApplication.main(new String[0]));
    }

    @Test
    void authenticatedWorkflowPersistsAcrossRestarts(@TempDir Path directory) {
        var url = "jdbc:h2:file:" + directory.resolve("gym");
        var date = LocalDate.of(2026, 1, 15);
        Credentials credentials;
        String trainerUsername;

        try (var context = openDatabase(url)) {
            var gym = context.getBean(GymFacade.class);
            var trainee = new Trainee();
            trainee.setFirstName("Trainee");
            trainee.setLastName("Example");
            var created = gym.createTrainee(trainee);
            credentials = new Credentials(created.getUsername(), created.getPassword());

            var type = new TrainingType();
            type.setName("yoga");
            var trainer = new Trainer();
            trainer.setFirstName("Trainer");
            trainer.setLastName("Example");
            trainer.setSpecialization(type);
            trainer.setActive(true);
            trainerUsername = gym.createTrainer(trainer).getUsername();

            gym.replaceTraineeTrainers(credentials, List.of(trainerUsername));
            gym.addTraining(credentials, credentials.username(), trainerUsername, "Yoga session", date, "yoga", 30);
        }

        try (var context = openDatabase(url)) {
            var gym = context.getBean(GymFacade.class);
            assertTrue(gym.matchesTrainee(credentials));
            var profile = gym.findTraineeByUsername(credentials);
            assertEquals(List.of(trainerUsername), profile.assignments().stream().map(Trainer::getUsername).toList());
            var training = gym.findTraineeTrainings(credentials, date, date, "Trainer", "yoga");
            assertEquals(List.of("Yoga session"), training.stream().map(TrainingView::name).toList());
        }
    }

    private static AnnotationConfigApplicationContext openDatabase(String url) {
        var context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("temporaryFileDatabase", Map.of("gym.db.url", url)));
        context.register(AppConfig.class);
        context.refresh();
        return context;
    }
}
