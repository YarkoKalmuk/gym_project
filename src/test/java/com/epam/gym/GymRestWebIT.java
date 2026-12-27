package com.epam.gym;

import com.epam.gym.config.AppConfig;
import com.epam.gym.config.RestWebConfig;
import com.epam.gym.security.JwtService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GymRestWebIT {
    @org.springframework.context.annotation.Configuration
    static class SecurityTestBeans {
        @org.springframework.context.annotation.Bean
        com.epam.gym.security.LoginAttemptService loginAttemptService() {
            return new com.epam.gym.security.LoginAttemptService();
        }

        @org.springframework.context.annotation.Bean
        JwtService jwtService() {
            return new JwtService("", 30);
        }

        @org.springframework.context.annotation.Bean
        AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder encoder) {
            var provider = new DaoAuthenticationProvider(users);
            provider.setPasswordEncoder(encoder);
            return new ProviderManager(provider);
        }
    }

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
                web.register(RestWebConfig.class, SecurityTestBeans.class);
                web.refresh();
                try {
                    MockMvc mvc = MockMvcBuilders.webAppContextSetup(web)
                            .addFilters(new com.epam.gym.web.RequestTransactionFilter()).build();
                    JsonNode traineeCredentials = json.readTree(mvc.perform(post("/api/trainees")
                                    .contentType("application/json")
                                    .content("""
                                            {"firstName":"Avery","lastName":"Trainee","dateOfBirth":"2001-04-05","address":"North Road"}
                                            """))
                            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
                    String traineeUsername = traineeCredentials.path("username").asText();
                    String traineePassword = traineeCredentials.path("password").asText();
                    var traineeAuth = auth(traineeUsername, "TRAINEE");

                    JsonNode trainerCredentials = json.readTree(mvc.perform(post("/api/trainers")
                                    .contentType("application/json")
                                    .content("""
                                            {"firstName":"Taylor","lastName":"Trainer","specialization":"yoga"}
                                            """))
                            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
                    String trainerUsername = trainerCredentials.path("username").asText();
                    var trainerAuth = auth(trainerUsername, "TRAINER");

                    mvc.perform(get("/api/trainees/another.user").principal(traineeAuth))
                            .andExpect(status().isForbidden());
                    mvc.perform(get("/api/trainers/" + traineeUsername).principal(traineeAuth))
                            .andExpect(status().isForbidden());

                    var profileResult = mvc.perform(get("/api/trainees/" + traineeUsername)
                                    .principal(traineeAuth))
                            .andExpect(status().isOk())
                            .andExpect(header().exists("X-Transaction-Id"))
                            .andReturn();
                    JsonNode profile = json.readTree(profileResult.getResponse().getContentAsString());
                    assertEquals("Avery", profile.path("firstName").asText());
                    assertEquals("2001-04-05", profile.path("dateOfBirth").asText());
                    assertFalse(profile.has("password"));

                    mvc.perform(put("/api/trainees/" + traineeUsername + "/trainers")
                                    .principal(traineeAuth).contentType("application/json")
                                    .content("{\"trainers\":[\"" + trainerUsername + "\"]}"))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$[0].username").value(trainerUsername));

                    mvc.perform(post("/api/trainings").principal(traineeAuth)
                                    .contentType("application/json").content("""
                                            {"traineeUsername":"%s","trainerUsername":"%s",
                                             "trainingName":"Morning yoga","trainingDate":"2025-03-10","trainingDuration":45}
                                            """.formatted(traineeUsername, trainerUsername)))
                            .andExpect(status().isOk());
                    mvc.perform(get("/api/trainees/" + traineeUsername + "/trainings")
                                    .principal(traineeAuth).param("periodFrom", "2025-03-10")
                                    .param("periodTo", "2025-03-10").param("trainingType", "yoga"))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$[0].trainingName").value("Morning yoga"))
                            .andExpect(jsonPath("$[0].trainingType").value("yoga"))
                            .andExpect(jsonPath("$[0].counterpartName").value("Taylor Trainer"));

                    mvc.perform(get("/api/training-types").principal(traineeAuth))
                            .andExpect(status().isOk()).andExpect(jsonPath("$[0].trainingTypeId").exists());
                    mvc.perform(get("/api/trainers/" + trainerUsername).principal(trainerAuth))
                            .andExpect(status().isOk()).andExpect(jsonPath("$.trainees[0].username").value(traineeUsername));

                    mvc.perform(post("/api/trainers").contentType("application/json")
                                    .content("""
                                            {"firstName":"Avery","lastName":"Trainee","specialization":"yoga"}
                                            """))
                            .andExpect(status().isBadRequest());
                    mvc.perform(post("/api/authentication/login").contentType("application/json")
                                    .content("{\"username\":\"" + traineeUsername + "\",\"password\":\"wrong\"}"))
                            .andExpect(status().isUnauthorized());
                    String loginToken = json.readTree(mvc.perform(post("/api/authentication/login")
                                    .contentType("application/json")
                                    .content("{\"username\":\"" + traineeUsername + "\",\"password\":\""
                                            + traineePassword + "\"}"))
                            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                            .path("token").asText();
                    assertFalse(loginToken.isBlank());
                    assertFalse(traineeCredentials.path("token").asText().isBlank());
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

    private static org.springframework.security.core.Authentication auth(String username, String role) {
        return org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
                username, null, java.util.List.of(
                        new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role)));
    }
}
