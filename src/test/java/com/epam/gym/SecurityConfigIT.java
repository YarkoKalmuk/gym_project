package com.epam.gym;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability
class SecurityConfigIT {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    @Test
    void protectsEndpointsExceptRegistrationAndHealth() throws Exception {
        mvc.perform(get("/api/trainees/someone"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.transactionId").isNotEmpty());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());

        var credentials = json.readTree(mvc.perform(post("/api/trainees")
                        .contentType("application/json")
                        .content("{\"firstName\":\"Avery\",\"lastName\":\"Trainee\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String username = credentials.path("username").asText();
        String password = credentials.path("password").asText();

        String token = credentials.path("token").asText();

        mvc.perform(get("/api/trainees/" + username).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/trainees/someone.else").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/trainers/" + username).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/trainees/" + username).with(request -> {
            request.addHeader("Authorization", "Basic "
                    + java.util.Base64.getEncoder().encodeToString((username + ":" + password).getBytes()));
            return request;
        })).andExpect(status().isUnauthorized());
    }

    @Test
    void changesPasswordWithOldPasswordAndTokenOnly() throws Exception {
        var credentials = register();
        String token = login(credentials[0], credentials[1]);

        mvc.perform(put("/api/authentication/password").header("Authorization", "Bearer " + token)
                        .contentType("application/json")
                        .content("{\"oldPassword\":\"wrong\",\"newPassword\":\"New-pass-1\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/authentication/password").header("Authorization", "Bearer " + token)
                        .contentType("application/json")
                        .content("{\"oldPassword\":\"" + credentials[1] + "\",\"newPassword\":\"New-pass-1\"}"))
                .andExpect(status().isOk());
        login(credentials[0], "New-pass-1");
    }

    @Test
    void loginIssuesTokenAndRegistrationReturnsOne() throws Exception {
        var credentials = json.readTree(mvc.perform(post("/api/trainers")
                        .contentType("application/json")
                        .content("{\"firstName\":\"Taylor\",\"lastName\":\"Trainer\",\"specialization\":\"yoga\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString());
        String username = credentials.path("username").asText();
        String password = credentials.path("password").asText();

        mvc.perform(post("/api/authentication/login").contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(post("/api/authentication/login").contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/training-types").header("Authorization", "Bearer garbage"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blocksLoginAfterThreeFailuresEvenWithCorrectPassword() throws Exception {
        var credentials = register();
        String body = "{\"username\":\"" + credentials[0] + "\",\"password\":\"wrong\"}";
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/authentication/login").contentType("application/json").content(body))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/authentication/login").contentType("application/json")
                        .content("{\"username\":\"" + credentials[0] + "\",\"password\":\"" + credentials[1] + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void logoutRejectsTheToken() throws Exception {
        var credentials = register();
        String token = login(credentials[0], credentials[1]);

        mvc.perform(get("/api/trainees/" + credentials[0]).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(post("/api/authentication/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/trainees/" + credentials[0]).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private String login(String username, String password) throws Exception {
        return json.readTree(mvc.perform(post("/api/authentication/login").contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("token").asText();
    }

    private String[] register() throws Exception {
        var created = json.readTree(mvc.perform(post("/api/trainees")
                        .contentType("application/json")
                        .content("{\"firstName\":\"Casey\",\"lastName\":\"Lock\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        return new String[]{created.path("username").asText(), created.path("password").asText()};
    }

    @Test
    void answersCorsPreflightForConfiguredOriginOnly() throws Exception {
        mvc.perform(options("/api/trainees/someone")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/trainees/someone")
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
