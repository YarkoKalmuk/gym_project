package com.epam.gym.web.controller;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.facade.GymFacade;
import com.epam.gym.web.RequestTransactionFilter;
import com.epam.gym.web.RestExceptionHandler;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.ProfileView;
import com.epam.gym.model.TrainingView;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GymRestControllersTest {
    private static final Credentials TRAINEE_CREDENTIALS = new Credentials("trainee.user", "secret");
    private static final Credentials TRAINER_CREDENTIALS = new Credentials("trainer.user", "secret");
    private GymFacade gym;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        gym = mock(GymFacade.class);
        var mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        var validator = new LocalValidatorFactoryBean();
        validator.setMessageInterpolator(new ParameterMessageInterpolator());
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(gym), new TraineeController(gym),
                        new TrainerController(gym), new TrainingController(gym))
                .setControllerAdvice(new RestExceptionHandler())
                .setValidator(validator)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .addFilters(new RequestTransactionFilter())
                .build();
    }

    @Test
    void registersBothRolesAndAuthenticatesThroughBasicCredentials() throws Exception {
        when(gym.createTrainee(any(Trainee.class))).thenAnswer(invocation -> {
            var trainee = invocation.getArgument(0, Trainee.class);
            trainee.setUsername("trainee.user");
            trainee.setPassword("generated-trainee-password");
            return trainee;
        });
        when(gym.createTrainer(any(Trainer.class))).thenAnswer(invocation -> {
            var trainer = invocation.getArgument(0, Trainer.class);
            trainer.setUsername("trainer.user");
            trainer.setPassword("generated-trainer-password");
            return trainer;
        });
        when(gym.matchesAny(TRAINEE_CREDENTIALS)).thenReturn(true);

        mvc.perform(post("/api/trainees").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Trainee","lastName":"User","dateOfBirth":"2000-01-02","address":"Street"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("trainee.user"))
                .andExpect(jsonPath("$.password").value("generated-trainee-password"));
        mvc.perform(post("/api/trainers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Trainer","lastName":"User","specialization":"yoga"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("trainer.user"))
                .andExpect(jsonPath("$.password").value("generated-trainer-password"));
        mvc.perform(get("/api/authentication").header("Authorization", basic(TRAINEE_CREDENTIALS)))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Transaction-Id"));
        verify(gym).matchesAny(TRAINEE_CREDENTIALS);
    }

    @Test
    void handlesTraineeProfileUpdateDeleteAndActivation() throws Exception {
        var trainee = new Trainee();
        trainee.setFirstName("Trainee");
        trainee.setLastName("User");
        trainee.setUsername(TRAINEE_CREDENTIALS.username());
        trainee.setActive(true);
        var trainer = new Trainer();
        trainer.setFirstName("Trainer");
        trainer.setLastName("User");
        trainer.setUsername("trainer.user");
        var specialization = new TrainingType();
        specialization.setName("yoga");
        trainer.setSpecialization(specialization);
        var view = new ProfileView<Trainee, Trainer>(trainee, List.of(trainer));
        when(gym.findTraineeByUsername(TRAINEE_CREDENTIALS)).thenReturn(view);
        when(gym.updateTrainee(eq(TRAINEE_CREDENTIALS), any(Trainee.class))).thenReturn(view);

        mvc.perform(get("/api/trainees/trainee.user").header("Authorization", basic(TRAINEE_CREDENTIALS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("trainee.user"))
                .andExpect(jsonPath("$.trainers[0].username").value("trainer.user"));
        mvc.perform(put("/api/trainees/trainee.user").header("Authorization", basic(TRAINEE_CREDENTIALS))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Trainee","lastName":"User","dateOfBirth":null,"address":null,"active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        mvc.perform(patch("/api/trainees/trainee.user/active").header("Authorization", basic(TRAINEE_CREDENTIALS))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/trainees/trainee.user").header("Authorization", basic(TRAINEE_CREDENTIALS)))
                .andExpect(status().isOk());
        verify(gym).setTraineeActive(TRAINEE_CREDENTIALS, false);
        verify(gym).deleteTraineeByUsername(TRAINEE_CREDENTIALS);
    }

    @Test
    void handlesTrainerProfileUpdateAndActivation() throws Exception {
        var trainer = new Trainer();
        trainer.setFirstName("Trainer");
        trainer.setLastName("User");
        trainer.setUsername(TRAINER_CREDENTIALS.username());
        trainer.setActive(true);
        var trainee = new Trainee();
        trainee.setFirstName("Trainee");
        trainee.setLastName("User");
        trainee.setUsername("trainee.user");
        var view = new ProfileView<Trainer, Trainee>(trainer, List.of(trainee));
        when(gym.findTrainerByUsername(TRAINER_CREDENTIALS)).thenReturn(view);
        when(gym.updateTrainer(eq(TRAINER_CREDENTIALS), any(Trainer.class))).thenReturn(view);

        mvc.perform(get("/api/trainers/trainer.user").header("Authorization", basic(TRAINER_CREDENTIALS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("trainer.user"))
                .andExpect(jsonPath("$.trainees[0].username").value("trainee.user"));
        mvc.perform(put("/api/trainers/trainer.user").header("Authorization", basic(TRAINER_CREDENTIALS))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Trainer\",\"lastName\":\"User\",\"active\":true}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/trainers/trainer.user/active").header("Authorization", basic(TRAINER_CREDENTIALS))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk());
        verify(gym).setTrainerActive(TRAINER_CREDENTIALS, false);
    }

    @Test
    void handlesAssignmentListsAndUnassignedTrainers() throws Exception {
        var trainer = new Trainer();
        trainer.setFirstName("Trainer");
        trainer.setLastName("User");
        trainer.setUsername("trainer.user");
        var specialization = new TrainingType();
        specialization.setName("yoga");
        trainer.setSpecialization(specialization);
        when(gym.findUnassignedTrainers(TRAINEE_CREDENTIALS)).thenReturn(List.of(trainer));
        when(gym.replaceTraineeTrainers(TRAINEE_CREDENTIALS, List.of("trainer.user"))).thenReturn(List.of(trainer));

        mvc.perform(get("/api/trainees/trainee.user/unassigned-trainers")
                        .header("Authorization", basic(TRAINEE_CREDENTIALS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("trainer.user"));
        mvc.perform(put("/api/trainees/trainee.user/trainers")
                        .header("Authorization", basic(TRAINEE_CREDENTIALS))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"trainers\":[\"trainer.user\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].specialization").value("yoga"));
        verify(gym).replaceTraineeTrainers(TRAINEE_CREDENTIALS, List.of("trainer.user"));
    }

    @Test
    void filtersTrainingListsAndAddsTraining() throws Exception {
        var date = LocalDate.of(2025, 3, 10);
        var row = new TrainingView(1L, "Session", "yoga", date, 45, "Trainee User", "Trainer User");
        when(gym.findTraineeTrainings(TRAINEE_CREDENTIALS, date, date, "Trainer", "yoga"))
                .thenReturn(List.of(row));
        when(gym.findTrainerTrainings(TRAINER_CREDENTIALS, date, date, "Trainee")).thenReturn(List.of(row));

        mvc.perform(get("/api/trainees/trainee.user/trainings")
                        .header("Authorization", basic(TRAINEE_CREDENTIALS))
                        .param("periodFrom", "2025-03-10").param("periodTo", "2025-03-10")
                        .param("trainerName", "Trainer").param("trainingType", "yoga"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingDate").value("2025-03-10"))
                .andExpect(jsonPath("$[0].counterpartName").value("Trainer User"));
        mvc.perform(get("/api/trainers/trainer.user/trainings")
                        .header("Authorization", basic(TRAINER_CREDENTIALS))
                        .param("periodFrom", "2025-03-10").param("periodTo", "2025-03-10")
                        .param("traineeName", "Trainee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].counterpartName").value("Trainee User"));
        mvc.perform(post("/api/trainings").header("Authorization", basic(TRAINEE_CREDENTIALS))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"traineeUsername":"trainee.user","trainerUsername":"trainer.user",
                                 "trainingName":"Session","trainingDate":"2025-03-10","trainingDuration":45}
                                """))
                .andExpect(status().isOk());
        verify(gym).addTraining(TRAINEE_CREDENTIALS, "trainee.user", "trainer.user",
                "Session", date, null, 45);
    }

    @Test
    void handlesTrainingTypesPasswordChangeAndStructuredErrors() throws Exception {
        var type = new TrainingType();
        type.setId(7L);
        type.setName("yoga");
        when(gym.matchesAny(TRAINEE_CREDENTIALS)).thenReturn(true);
        when(gym.trainingTypes()).thenReturn(List.of(type));

        mvc.perform(get("/api/training-types").header("Authorization", basic(TRAINEE_CREDENTIALS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingType").value("yoga"))
                .andExpect(jsonPath("$[0].trainingTypeId").value(7));
        mvc.perform(put("/api/authentication/password").header("Authorization", basic(TRAINEE_CREDENTIALS))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"newPassword\":\"new-secret\"}"))
                .andExpect(status().isOk());
        verify(gym).changePassword(TRAINEE_CREDENTIALS, "new-secret");

        mvc.perform(post("/api/trainees").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"\",\"lastName\":\"User\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.transactionId").isNotEmpty());
        when(gym.matchesAny(new Credentials("trainee.user", "wrong"))).thenReturn(false);
        mvc.perform(get("/api/authentication").header("Authorization", basic(new Credentials("trainee.user", "wrong"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials or access denied"));
        mvc.perform(get("/api/trainees/trainee.user").header("Authorization", basic(TRAINER_CREDENTIALS)))
                .andExpect(status().isUnauthorized());
    }

    private static String basic(Credentials credentials) {
        String value = credentials.username() + ":" + credentials.password();
        return "Basic " + java.util.Base64.getEncoder().encodeToString(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
