package com.epam.gym.web.controller;

import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.dto.RegistrationResponse;
import com.epam.gym.security.JwtService;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.Role;
import org.springframework.security.core.Authentication;
import com.epam.gym.model.dto.ActiveStateRequest;
import com.epam.gym.model.dto.TraineeProfileResponse;
import com.epam.gym.model.dto.TraineeRegistrationRequest;
import com.epam.gym.model.dto.TraineeUpdateRequest;
import com.epam.gym.model.dto.TrainerListUpdateRequest;
import com.epam.gym.model.dto.TrainerSummaryResponse;
import com.epam.gym.model.dto.TrainingResponse;
import com.epam.gym.metrics.GymMetrics;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/trainees")
@Tag(name = "Trainees")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "Authentication failed", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "404", description = "Trainee or related resource was not found", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Request conflicts with current state", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "500", description = "Unexpected server error", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class)))
})
public class TraineeController {
    private final GymFacade gym;
    private final GymMetrics metrics;
    private final JwtService jwtService;

    @Autowired
    public TraineeController(GymFacade gym, GymMetrics metrics, JwtService jwtService) {
        this.gym = gym;
        this.metrics = metrics;
        this.jwtService = jwtService;
    }

    public TraineeController(GymFacade gym) {
        this(gym, new GymMetrics(new io.micrometer.core.instrument.simple.SimpleMeterRegistry()),
                new JwtService("", 30));
    }

    @PostMapping
    @SecurityRequirements
    @Operation(summary = "Register a trainee", description = "Creates a trainee account and returns its generated credentials and a bearer token.")
    public ResponseEntity<RegistrationResponse> register(
            @Valid @RequestBody TraineeRegistrationRequest request) {
        var created = gym.createTrainee(request);
        metrics.profileRegistered("trainee");
        var response = new RegistrationResponse(created.username(), created.password(),
                jwtService.issue(created.username(), Role.TRAINEE));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{username}")
    @Operation(summary = "Get the authenticated trainee profile")
    public TraineeProfileResponse profile(
            Authentication authentication,
            @PathVariable("username") String username) {
        Credentials credentials = RestCredentials.requireRole(authentication, username, Role.TRAINEE);
        return gym.findTraineeByUsername(credentials);
    }

    @PutMapping("/{username}")
    @Operation(summary = "Update the authenticated trainee profile")
    public TraineeProfileResponse update(
            Authentication authentication,
            @PathVariable("username") String username,
            @Valid @RequestBody TraineeUpdateRequest request) {
        Credentials credentials = RestCredentials.requireRole(authentication, username, Role.TRAINEE);
        return gym.updateTrainee(credentials, request);
    }

    @DeleteMapping("/{username}")
    @Operation(summary = "Delete the authenticated trainee profile")
    public ResponseEntity<Void> delete(
            Authentication authentication,
            @PathVariable("username") String username) {
        Credentials credentials = RestCredentials.requireRole(authentication, username, Role.TRAINEE);
        gym.deleteTraineeByUsername(credentials);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{username}/unassigned-trainers")
    @Operation(summary = "List active trainers not assigned to the trainee")
    public List<TrainerSummaryResponse> unassignedTrainers(
            Authentication authentication,
            @PathVariable("username") String username) {
        Credentials credentials = RestCredentials.requireRole(authentication, username, Role.TRAINEE);
        return gym.findUnassignedTrainers(credentials);
    }

    @PutMapping("/{username}/trainers")
    @Operation(summary = "Replace the trainee's trainer assignments")
    public List<TrainerSummaryResponse> replaceTrainers(
            Authentication authentication,
            @PathVariable("username") String username,
            @Valid @RequestBody TrainerListUpdateRequest request) {
        Credentials credentials = RestCredentials.requireRole(authentication, username, Role.TRAINEE);
        return gym.replaceTraineeTrainers(credentials, request.trainers());
    }

    @GetMapping("/{username}/trainings")
    @Operation(summary = "List trainee trainings with optional filters")
    public List<TrainingResponse> trainings(
            Authentication authentication,
            @PathVariable("username") String username,
            @RequestParam(name = "periodFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @RequestParam(name = "periodTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @RequestParam(name = "trainerName", required = false) String trainerName,
            @RequestParam(name = "trainingType", required = false) String trainingType) {
        Credentials credentials = RestCredentials.requireRole(authentication, username, Role.TRAINEE);
        return gym.findTraineeTrainings(credentials, periodFrom, periodTo, trainerName, trainingType);
    }

    @PatchMapping("/{username}/active")
    @Operation(summary = "Change the trainee active state")
    public ResponseEntity<Void> setActive(
            Authentication authentication,
            @PathVariable("username") String username,
            @Valid @RequestBody ActiveStateRequest request) {
        Credentials credentials = RestCredentials.requireRole(authentication, username, Role.TRAINEE);
        gym.setTraineeActive(credentials, request.active());
        return ResponseEntity.ok().build();
    }
}
