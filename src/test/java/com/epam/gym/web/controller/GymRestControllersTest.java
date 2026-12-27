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
import com.epam.gym.metrics.GymMetrics;
import com.epam.gym.security.JwtService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GymRestControllersTest {
    private static final Credentials TRAINEE_CREDENTIALS = new Credentials("trainee.user", null);
    private static final Credentials TRAINER_CREDENTIALS = new Credentials("trainer.user", null);
    private static final Authentication TRAINEE_AUTH = UsernamePasswordAuthenticationToken.authenticated(
            "trainee.user", null, List.of(new SimpleGrantedAuthority("ROLE_TRAINEE")));
    private static final Authentication TRAINER_AUTH = UsernamePasswordAuthenticationToken.authenticated(
            "trainer.user", null, List.of(new SimpleGrantedAuthority("ROLE_TRAINER")));
    private GymFacade gym;
    private MockMvc mvc;
    private final JwtService jwtService = new JwtService("", 30);

    @BeforeEach
    void setUp() {
        gym = mock(GymFacade.class);
        var mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        var validator = new LocalValidatorFactoryBean();
        validator.setMessageInterpolator(new ParameterMessageInterpolator());
        validator.afterPropertiesSet();
        AuthenticationManager authenticationManager = authentication -> {
            if (!"secret".equals(authentication.getCredentials())) {
                throw new BadCredentialsException("bad credentials");
            }
            return UsernamePasswordAuthenticationToken.authenticated(authentication.getName(), null,
                    List.of(new SimpleGrantedAuthority("ROLE_TRAINEE")));
        };
        var metrics = new GymMetrics(new SimpleMeterRegistry());
        mvc = MockMvcBuilders.standaloneSetup(
                        new AuthController(gym, metrics, authenticationManager, jwtService,
                                new com.epam.gym.security.LoginAttemptService()),
                        new TraineeController(gym, metrics, jwtService),
                        new TrainerController(gym, metrics, jwtService), new TrainingController(gym))
                .setControllerAdvice(new RestExceptionHandler())
                .setValidator(validator)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .addFilters(new RequestTransactionFilter())
                .build();
    }

    private org.springframework.test.web.servlet.ResultMatcher tokenHasRole(String role) {
        return result -> assertEquals(role, jwtService.decode(com.jayway.jsonpath.JsonPath.<String>read(
                result.getResponse().getContentAsString(), "$.token")).getClaimAsString("role"));
    }

    @Test
    void registersBothRolesAndIssuesTokens() throws Exception {
        when(gym.createTrainee(any(TraineeRegistrationRequest.class)))
                .thenReturn(new Credentials("trainee.user", "generated-trainee-password"));
        when(gym.createTrainer(any(TrainerRegistrationRequest.class)))
                .thenReturn(new Credentials("trainer.user", "generated-trainer-password"));

        mvc.perform(post("/api/trainees").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Trainee","lastName":"User","dateOfBirth":"2000-01-02","address":"Street"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("trainee.user"))
                .andExpect(jsonPath("$.password").value("generated-trainee-password"))
                .andExpect(tokenHasRole("TRAINEE"));
        mvc.perform(post("/api/trainers").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Trainer","lastName":"User","specialization":"yoga"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("trainer.user"))
                .andExpect(jsonPath("$.password").value("generated-trainer-password"))
                .andExpect(tokenHasRole("TRAINER"));
        mvc.perform(get("/api/training-types").principal(TRAINEE_AUTH))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Transaction-Id"));
        verify(gym).createTrainee(new TraineeRegistrationRequest("Trainee", "User",
                LocalDate.of(2000, 1, 2), "Street"));
        verify(gym).createTrainer(new TrainerRegistrationRequest("Trainer", "User", "yoga"));
    }

    @Test
    void loginReturnsTokenForValidCredentialsAndRejectsInvalidOnes() throws Exception {
        mvc.perform(post("/api/authentication/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"trainee.user\",\"password\":\"secret\"}"))
                .andExpect(status().isOk())
                .andExpect(tokenHasRole("TRAINEE"))
                .andExpect(result -> assertEquals("trainee.user", jwtService.decode(
                        com.jayway.jsonpath.JsonPath.<String>read(result.getResponse().getContentAsString(),
                                "$.token")).getSubject()));
        mvc.perform(post("/api/authentication/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"trainee.user\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials or access denied"));
        mvc.perform(post("/api/authentication/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"secret\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void handlesTraineeProfileUpdateDeleteAndActivation() throws Exception {
        var trainer = new TrainerSummaryResponse("trainer.user", "Trainer", "User", "yoga");
        var view = new TraineeProfileResponse(TRAINEE_CREDENTIALS.username(), "Trainee", "User",
                null, null, true, List.of(trainer));
        when(gym.findTraineeByUsername(TRAINEE_CREDENTIALS)).thenReturn(view);
        when(gym.updateTrainee(eq(TRAINEE_CREDENTIALS), any(TraineeUpdateRequest.class))).thenReturn(view);

        mvc.perform(get("/api/trainees/trainee.user").principal(TRAINEE_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("trainee.user"))
                .andExpect(jsonPath("$.trainers[0].username").value("trainer.user"));
        mvc.perform(put("/api/trainees/trainee.user").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Trainee","lastName":"User","dateOfBirth":null,"address":null,"active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        mvc.perform(patch("/api/trainees/trainee.user/active").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/trainees/trainee.user").principal(TRAINEE_AUTH))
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

        mvc.perform(get("/api/trainers/trainer.user").principal(TRAINER_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("trainer.user"))
                .andExpect(jsonPath("$.trainees[0].username").value("trainee.user"));
        mvc.perform(put("/api/trainers/trainer.user").principal(TRAINER_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Trainer\",\"lastName\":\"User\",\"active\":true}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/trainers/trainer.user/active").principal(TRAINER_AUTH)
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
                        .principal(TRAINEE_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("trainer.user"));
        mvc.perform(put("/api/trainees/trainee.user/trainers")
                        .principal(TRAINEE_AUTH)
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
                        .principal(TRAINEE_AUTH)
                        .param("periodFrom", "2025-03-10").param("periodTo", "2025-03-10")
                        .param("trainerName", "Trainer").param("trainingType", "yoga"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingDate").value("2025-03-10"))
                .andExpect(jsonPath("$[0].counterpartName").value("Trainer User"));
        mvc.perform(get("/api/trainers/trainer.user/trainings")
                        .principal(TRAINER_AUTH)
                        .param("periodFrom", "2025-03-10").param("periodTo", "2025-03-10")
                        .param("traineeName", "Trainee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].counterpartName").value("Trainee User"));
        mvc.perform(post("/api/trainings").principal(TRAINEE_AUTH)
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
        when(gym.trainingTypes(TRAINEE_CREDENTIALS)).thenReturn(List.of(type));

        mvc.perform(get("/api/training-types").principal(TRAINEE_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingType").value("yoga"))
                .andExpect(jsonPath("$[0].trainingTypeId").value(7));
        mvc.perform(put("/api/authentication/password").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"oldPassword\":\"old-secret\",\"newPassword\":\"new-secret\"}"))
                .andExpect(status().isOk());
        verify(gym).changePassword(new Credentials("trainee.user", "old-secret"), "new-secret");

        mvc.perform(post("/api/trainees").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"\",\"lastName\":\"User\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.transactionId").isNotEmpty());
        mvc.perform(get("/api/trainees/trainee.user").principal(TRAINER_AUTH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));
    }

    @Test
    void rejectsOtherUsersAndWrongRolesBeforeCallingOperations() throws Exception {
        String training = """
                {"traineeUsername":"someone.else","trainerUsername":"another.one",
                 "trainingName":"Session","trainingDate":"2025-03-10","trainingDuration":45}
                """;
        List<MockHttpServletRequestBuilder> requests = List.of(
                get("/api/trainees/other.user").principal(TRAINEE_AUTH),
                put("/api/trainees/other.user").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"First\",\"lastName\":\"Last\",\"active\":true}"),
                delete("/api/trainees/other.user").principal(TRAINEE_AUTH),
                get("/api/trainees/other.user/unassigned-trainers").principal(TRAINEE_AUTH),
                put("/api/trainees/other.user/trainers").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"trainers\":[]}"),
                get("/api/trainees/other.user/trainings").principal(TRAINEE_AUTH),
                patch("/api/trainees/other.user/active").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"),
                get("/api/trainees/trainer.user").principal(TRAINER_AUTH),
                get("/api/trainers/trainee.user").principal(TRAINEE_AUTH),
                put("/api/trainers/trainee.user").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"First\",\"lastName\":\"Last\",\"active\":true}"),
                get("/api/trainers/trainee.user/trainings").principal(TRAINEE_AUTH),
                patch("/api/trainers/trainee.user/active").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"),
                post("/api/trainings").principal(TRAINEE_AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content(training));

        for (var request : requests) {
            mvc.perform(request).andExpect(status().isForbidden());
        }
        verifyNoInteractions(gym);
    }

    @Test
    void trainerParticipantCanAddTraining() throws Exception {
        mvc.perform(post("/api/trainings").principal(TRAINER_AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"traineeUsername":"trainee.user","trainerUsername":"trainer.user",
                                 "trainingName":"Session","trainingDate":"2025-03-10","trainingDuration":45}
                                """))
                .andExpect(status().isOk());
        verify(gym).addTraining(TRAINER_CREDENTIALS, "trainee.user", "trainer.user", "Session",
                LocalDate.of(2025, 3, 10), null, 45);
    }
}
