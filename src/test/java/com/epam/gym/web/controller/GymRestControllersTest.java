package com.epam.gym.web.controller;

import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TrainerRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerUpdateRequest;
import com.epam.gym.model.dto.TraineeSummaryResponse;
import com.epam.gym.model.dto.TrainerSummaryResponse;
import com.epam.gym.model.dto.TrainingTypeResponse;
import com.epam.gym.model.dto.TraineeProfileResponse;
import com.epam.gym.model.dto.TrainerProfileResponse;
import com.epam.gym.model.dto.TrainingResponse;
import com.epam.gym.facade.GymFacade;
import com.epam.gym.web.RequestTransactionFilter;
import com.epam.gym.web.RestExceptionHandler;
import com.epam.gym.model.Credentials;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.MissingRequestHeaderException;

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
        when(gym.matchesTrainee(TRAINEE_CREDENTIALS)).thenReturn(true);
        when(gym.matchesTrainer(TRAINER_CREDENTIALS)).thenReturn(true);
        when(gym.matchesAny(TRAINEE_CREDENTIALS)).thenReturn(true);
        var mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        var validator = new LocalValidatorFactoryBean();
        validator.setMessageInterpolator(new ParameterMessageInterpolator());
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(gym), new TraineeController(gym),
                        new TrainerController(gym), new TrainingController(gym))
                .setControllerAdvice(new RestExceptionHandler())
                .setCustomArgumentResolvers(new CredentialsArgumentResolver())
                .setValidator(validator)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .addFilters(new RequestTransactionFilter())
                .build();
    }

    @Test
    void registersBothRolesAndAuthenticatesThroughBasicCredentials() throws Exception {
        when(gym.createTrainee(any(TraineeRegistrationRequest.class)))
                .thenReturn(new Credentials("trainee.user", "generated-trainee-password"));
        when(gym.createTrainer(any(TrainerRegistrationRequest.class)))
                .thenReturn(new Credentials("trainer.user", "generated-trainer-password"));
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
        verify(gym).createTrainee(new TraineeRegistrationRequest("Trainee", "User",
                LocalDate.of(2000, 1, 2), "Street"));
        verify(gym).createTrainer(new TrainerRegistrationRequest("Trainer", "User", "yoga"));
        verify(gym).matchesAny(TRAINEE_CREDENTIALS);
    }

    @Test
    void handlesTraineeProfileUpdateDeleteAndActivation() throws Exception {
        var trainer = new TrainerSummaryResponse("trainer.user", "Trainer", "User", "yoga");
        var view = new TraineeProfileResponse(TRAINEE_CREDENTIALS.username(), "Trainee", "User",
                null, null, true, List.of(trainer));
        when(gym.findTraineeByUsername(TRAINEE_CREDENTIALS)).thenReturn(view);
        when(gym.updateTrainee(eq(TRAINEE_CREDENTIALS), any(TraineeUpdateRequest.class))).thenReturn(view);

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
        var trainee = new TraineeSummaryResponse("trainee.user", "Trainee", "User");
        var view = new TrainerProfileResponse(TRAINER_CREDENTIALS.username(), "Trainer", "User", "yoga",
                true, List.of(trainee));
        when(gym.findTrainerByUsername(TRAINER_CREDENTIALS)).thenReturn(view);
        when(gym.updateTrainer(eq(TRAINER_CREDENTIALS), any(TrainerUpdateRequest.class))).thenReturn(view);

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
        var trainer = new TrainerSummaryResponse("trainer.user", "Trainer", "User", "yoga");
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
        var row = new TrainingResponse("Session", date, "yoga", 45, "Trainer User");
        var trainerRow = new TrainingResponse("Session", date, "yoga", 45, "Trainee User");
        when(gym.findTraineeTrainings(TRAINEE_CREDENTIALS, date, date, "Trainer", "yoga"))
                .thenReturn(List.of(row));
        when(gym.findTrainerTrainings(TRAINER_CREDENTIALS, date, date, "Trainee")).thenReturn(List.of(trainerRow));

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
        var type = new TrainingTypeResponse("yoga", 7L);
        when(gym.matchesAny(TRAINEE_CREDENTIALS)).thenReturn(true);
        when(gym.trainingTypes(TRAINEE_CREDENTIALS)).thenReturn(List.of(type));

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

    @Test
    void protectedEndpointsRejectMissingAuthorizationBeforeCallingTheFacade() throws Exception {
        List<MockHttpServletRequestBuilder> requests = List.of(
                get("/api/authentication"),
                put("/api/authentication/password"),
                get("/api/trainees/trainee.user"),
                put("/api/trainees/trainee.user"),
                delete("/api/trainees/trainee.user"),
                get("/api/trainees/trainee.user/unassigned-trainers"),
                put("/api/trainees/trainee.user/trainers"),
                get("/api/trainees/trainee.user/trainings"),
                patch("/api/trainees/trainee.user/active"),
                get("/api/trainers/trainer.user"),
                put("/api/trainers/trainer.user"),
                get("/api/trainers/trainer.user/trainings"),
                patch("/api/trainers/trainer.user/active"),
                post("/api/trainings"),
                get("/api/training-types"));

        for (var request : requests) {
            mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid credentials or access denied"))
                    .andExpect(jsonPath("$.transactionId").isNotEmpty())
                    .andExpect(result -> assertInstanceOf(MissingRequestHeaderException.class,
                            result.getResolvedException()));
        }
        verifyNoInteractions(gym);
    }

    @Test
    void malformedAuthorizationIsStillRejected() throws Exception {
        mvc.perform(get("/api/authentication").header("Authorization", "Basic not-base64!"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials or access denied"));
        verifyNoInteractions(gym);
    }

    @Test
    void protectedEndpointsRejectInvalidPasswordsBeforeCallingOperations() throws Exception {
        var traineeAuth = basic(new Credentials("trainee.user", "wrong"));
        var trainerAuth = basic(new Credentials("trainer.user", "wrong"));
        List<MockHttpServletRequestBuilder> requests = List.of(
                get("/api/authentication").header("Authorization", traineeAuth),
                put("/api/authentication/password").header("Authorization", traineeAuth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"newPassword\":\"new-secret\"}"),
                get("/api/trainees/trainee.user").header("Authorization", traineeAuth),
                put("/api/trainees/trainee.user").header("Authorization", traineeAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"First\",\"lastName\":\"Last\",\"active\":true}"),
                delete("/api/trainees/trainee.user").header("Authorization", traineeAuth),
                get("/api/trainees/trainee.user/unassigned-trainers").header("Authorization", traineeAuth),
                put("/api/trainees/trainee.user/trainers").header("Authorization", traineeAuth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"trainers\":[]}"),
                get("/api/trainees/trainee.user/trainings").header("Authorization", traineeAuth),
                patch("/api/trainees/trainee.user/active").header("Authorization", traineeAuth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"),
                get("/api/trainers/trainer.user").header("Authorization", trainerAuth),
                put("/api/trainers/trainer.user").header("Authorization", trainerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"First\",\"lastName\":\"Last\",\"active\":true}"),
                get("/api/trainers/trainer.user/trainings").header("Authorization", trainerAuth),
                patch("/api/trainers/trainer.user/active").header("Authorization", trainerAuth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"),
                post("/api/trainings").header("Authorization", traineeAuth)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"traineeUsername":"trainee.user","trainerUsername":"trainer.user",
                                 "trainingName":"Session","trainingDate":"2025-03-10","trainingDuration":45}
                                """),
                get("/api/training-types").header("Authorization", traineeAuth));

        for (var request : requests) {
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
        verify(gym, never()).changePassword(any(), anyString());
        verify(gym, never()).findTraineeByUsername(any());
        verify(gym, never()).updateTrainee(any(), any());
        verify(gym, never()).deleteTraineeByUsername(any());
        verify(gym, never()).findUnassignedTrainers(any());
        verify(gym, never()).replaceTraineeTrainers(any(), any());
        verify(gym, never()).findTraineeTrainings(any(), any(), any(), any(), any());
        verify(gym, never()).setTraineeActive(any(), anyBoolean());
        verify(gym, never()).findTrainerByUsername(any());
        verify(gym, never()).updateTrainer(any(), any());
        verify(gym, never()).findTrainerTrainings(any(), any(), any(), any());
        verify(gym, never()).setTrainerActive(any(), anyBoolean());
        verify(gym, never()).addTraining(any(), any(), any(), any(), any(), any(), anyInt());
        verify(gym, never()).trainingTypes(any());
    }

    private static String basic(Credentials credentials) {
        String value = credentials.username() + ":" + credentials.password();
        return "Basic " + java.util.Base64.getEncoder().encodeToString(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
