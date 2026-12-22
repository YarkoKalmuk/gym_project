package com.epam.gym;

import com.epam.gym.config.AppConfig;
import com.epam.gym.config.RestWebConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GymRestWebIT {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void servesJsonOperationsWithRealServicesAndH2(@TempDir Path tempDir) throws Exception {
        String oldConfig = System.getProperty("gym.config");
        Path properties = tempDir.resolve("rest-it.properties");
        Files.writeString(properties, "gym.db.url=jdbc:h2:mem:rest-web-it-" + UUID.randomUUID()
                + ";DB_CLOSE_DELAY=-1\ngym.db.username=sa\ngym.db.password=\n", StandardCharsets.UTF_8);

        try {
            System.setProperty("gym.config", properties.toUri().toString());
            try (var root = new AnnotationConfigApplicationContext(AppConfig.class)) {
                var web = new AnnotationConfigWebApplicationContext();
                web.setParent(root);
                web.setServletContext(new MockServletContext());
                web.register(RestWebConfig.class);
                web.refresh();
                try {
                    MockMvc mvc = MockMvcBuilders.webAppContextSetup(web)
                            .addFilters(new com.epam.gym.web.RequestTransactionFilter()).build();
                    mvc.perform(get("/api/authentication"))
                            .andExpect(status().isUnauthorized())
                            .andExpect(jsonPath("$.message").value("Invalid credentials or access denied"));
                    JsonNode traineeCredentials = json.readTree(mvc.perform(post("/api/trainees")
                                    .contentType("application/json")
                                    .content("""
                                            {"firstName":"Avery","lastName":"Trainee","dateOfBirth":"2001-04-05","address":"North Road"}
                                            """))
                            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
                    String traineeUsername = traineeCredentials.path("username").asText();
                    String traineePassword = traineeCredentials.path("password").asText();
                    String traineeAuth = basic(traineeUsername, traineePassword);

                    JsonNode trainerCredentials = json.readTree(mvc.perform(post("/api/trainers")
                                    .contentType("application/json")
                                    .content("""
                                            {"firstName":"Taylor","lastName":"Trainer","specialization":"yoga"}
                                            """))
                            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
                    String trainerUsername = trainerCredentials.path("username").asText();
                    String trainerAuth = basic(trainerUsername, trainerCredentials.path("password").asText());

                    String wrongAuth = basic(traineeUsername, "wrong");
                    mvc.perform(get("/api/trainees/" + traineeUsername).header("Authorization", wrongAuth))
                            .andExpect(status().isUnauthorized());
                    mvc.perform(put("/api/trainees/" + traineeUsername).header("Authorization", wrongAuth)
                                    .contentType("application/json")
                                    .content("{\"firstName\":\"Changed\",\"lastName\":\"Trainee\",\"active\":true}"))
                            .andExpect(status().isUnauthorized());
                    mvc.perform(delete("/api/trainees/" + traineeUsername).header("Authorization", wrongAuth))
                            .andExpect(status().isUnauthorized());
                    mvc.perform(get("/api/trainers/" + traineeUsername).header("Authorization", traineeAuth))
                            .andExpect(status().isUnauthorized());

                    var profileResult = mvc.perform(get("/api/trainees/" + traineeUsername)
                                    .header("Authorization", traineeAuth))
                            .andExpect(status().isOk())
                            .andExpect(header().exists("X-Transaction-Id"))
                            .andReturn();
                    JsonNode profile = json.readTree(profileResult.getResponse().getContentAsString());
                    assertEquals("Avery", profile.path("firstName").asText());
                    assertEquals("2001-04-05", profile.path("dateOfBirth").asText());
                    assertFalse(profile.has("password"));

                    mvc.perform(put("/api/trainees/" + traineeUsername + "/trainers")
                                    .header("Authorization", traineeAuth).contentType("application/json")
                                    .content("{\"trainers\":[\"" + trainerUsername + "\"]}"))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$[0].username").value(trainerUsername));

                    mvc.perform(post("/api/trainings").header("Authorization", traineeAuth)
                                    .contentType("application/json").content("""
                                            {"traineeUsername":"%s","trainerUsername":"%s",
                                             "trainingName":"Morning yoga","trainingDate":"2025-03-10","trainingDuration":45}
                                            """.formatted(traineeUsername, trainerUsername)))
                            .andExpect(status().isOk());
                    mvc.perform(get("/api/trainees/" + traineeUsername + "/trainings")
                                    .header("Authorization", traineeAuth).param("periodFrom", "2025-03-10")
                                    .param("periodTo", "2025-03-10").param("trainingType", "yoga"))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$[0].trainingName").value("Morning yoga"))
                            .andExpect(jsonPath("$[0].trainingType").value("yoga"))
                            .andExpect(jsonPath("$[0].counterpartName").value("Taylor Trainer"));

                    mvc.perform(get("/api/training-types").header("Authorization", traineeAuth))
                            .andExpect(status().isOk()).andExpect(jsonPath("$[0].trainingTypeId").exists());
                    mvc.perform(get("/api/trainers/" + trainerUsername).header("Authorization", trainerAuth))
                            .andExpect(status().isOk()).andExpect(jsonPath("$.trainees[0].username").value(traineeUsername));

                    mvc.perform(post("/api/trainers").contentType("application/json")
                                    .content("""
                                            {"firstName":"Avery","lastName":"Trainee","specialization":"yoga"}
                                            """))
                            .andExpect(status().isBadRequest());
                    mvc.perform(get("/api/authentication").header("Authorization", basic(traineeUsername, "wrong")))
                            .andExpect(status().isUnauthorized());
                } finally {
                    web.close();
                }
            }
        } finally {
            if (oldConfig == null) {
                System.clearProperty("gym.config");
            } else {
                System.setProperty("gym.config", oldConfig);
            }
        }
    }

    private static String basic(String username, String password) {
        String token = Base64.getEncoder().encodeToString((username + ":" + password)
                .getBytes(StandardCharsets.UTF_8));
        return "Basic " + token;
    }
}
