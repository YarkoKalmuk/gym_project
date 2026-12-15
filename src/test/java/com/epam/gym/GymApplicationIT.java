package com.epam.gym;

import com.epam.gym.config.AppConfig;
import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TrainerSummaryResponse;
import com.epam.gym.model.dto.TrainingResponse;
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
            credentials = gym.createTrainee(new TraineeRegistrationRequest("Trainee", "Example", null, null));
            trainerUsername = gym.createTrainer(new TrainerRegistrationRequest("Trainer", "Example", "yoga")).username();

            gym.replaceTraineeTrainers(credentials, List.of(trainerUsername));
            gym.addTraining(credentials, credentials.username(), trainerUsername, "Yoga session", date, "yoga", 30);
        }

        try (var context = openDatabase(url)) {
            var gym = context.getBean(GymFacade.class);
            assertTrue(gym.matchesTrainee(credentials));
            var profile = gym.findTraineeByUsername(credentials);
            assertEquals(List.of(trainerUsername), profile.trainers().stream().map(TrainerSummaryResponse::username).toList());
            var training = gym.findTraineeTrainings(credentials, date, date, "Trainer", "yoga");
            assertEquals(List.of("Yoga session"), training.stream().map(TrainingResponse::trainingName).toList());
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
