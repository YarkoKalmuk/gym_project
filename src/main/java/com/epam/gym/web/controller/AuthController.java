package com.epam.gym.web.controller;

import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.dto.ChangePasswordRequest;
import com.epam.gym.metrics.GymMetrics;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/authentication")
@Tag(name = "Authentication")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "Authentication failed", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Request conflicts with current state", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "500", description = "Unexpected server error", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class)))
})
public class AuthController {
    private final GymFacade gym;
    private final GymMetrics metrics;

    @Autowired
    public AuthController(GymFacade gym, GymMetrics metrics) {
        this.gym = gym;
        this.metrics = metrics;
    }

    public AuthController(GymFacade gym) {
        this(gym, new GymMetrics(new io.micrometer.core.instrument.simple.SimpleMeterRegistry()));
    }

    @GetMapping
    @Operation(summary = "Authenticate a trainee or trainer")
    public ResponseEntity<Void> login(
            @CurrentCredentials Credentials credentials) {
        RestCredentials.requireAny(credentials, gym);
        metrics.authenticationSucceeded();
        return ResponseEntity.ok().build();
    }

    @PutMapping("/password")
    @Operation(summary = "Change the authenticated account password")
    public ResponseEntity<Void> changePassword(
            @CurrentCredentials Credentials credentials,
            @Valid @RequestBody ChangePasswordRequest request) {
        RestCredentials.requireAny(credentials, gym);
        gym.changePassword(credentials, request.newPassword());
        return ResponseEntity.ok().build();
    }
}
