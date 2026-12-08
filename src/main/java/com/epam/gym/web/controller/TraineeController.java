package com.epam.gym.web.controller;

import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import com.epam.gym.web.dto.ActiveStateRequest;
import com.epam.gym.web.dto.CredentialsResponse;
import com.epam.gym.web.dto.TraineeProfileResponse;
import com.epam.gym.web.dto.TraineeRegistrationRequest;
import com.epam.gym.web.dto.TraineeUpdateRequest;
import com.epam.gym.web.dto.TrainerListUpdateRequest;
import com.epam.gym.web.dto.TrainerSummaryResponse;
import com.epam.gym.web.dto.TrainingResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/trainees")
@Tag(name = "Trainees")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "Authentication failed", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "404", description = "Trainee or related resource was not found", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Request conflicts with current state", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "500", description = "Unexpected server error", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class)))
})
public class TraineeController {
    private final GymFacade gym;

    public TraineeController(GymFacade gym) {
        this.gym = gym;
    }

    @PostMapping
    @Operation(summary = "Register a trainee", description = "Creates a trainee account and returns its generated credentials.")
    public ResponseEntity<CredentialsResponse> register(
            @Valid @RequestBody TraineeRegistrationRequest request) {
        var created = gym.createTrainee(RestMapper.toTrainee(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(RestMapper.credentials(created));
    }

    @GetMapping("/{username}")
    @Operation(summary = "Get the authenticated trainee profile")
    public TraineeProfileResponse profile(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username) {
        Credentials credentials = RestCredentials.fromAuthorization(authorization);
        RestCredentials.requirePathOwner(username, credentials);
        return RestMapper.traineeProfile(gym.findTraineeByUsername(credentials));
    }

    @PutMapping("/{username}")
    @Operation(summary = "Update the authenticated trainee profile")
    public TraineeProfileResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @Valid @RequestBody TraineeUpdateRequest request) {
        Credentials credentials = RestCredentials.fromAuthorization(authorization);
        RestCredentials.requirePathOwner(username, credentials);
        return RestMapper.traineeProfile(gym.updateTrainee(credentials, RestMapper.toTrainee(request)));
    }

    @DeleteMapping("/{username}")
    @Operation(summary = "Delete the authenticated trainee profile")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username) {
        Credentials credentials = RestCredentials.fromAuthorization(authorization);
        RestCredentials.requirePathOwner(username, credentials);
        gym.deleteTraineeByUsername(credentials);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{username}/unassigned-trainers")
    @Operation(summary = "List active trainers not assigned to the trainee")
    public List<TrainerSummaryResponse> unassignedTrainers(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username) {
        Credentials credentials = RestCredentials.fromAuthorization(authorization);
        RestCredentials.requirePathOwner(username, credentials);
        return RestMapper.trainers(gym.findUnassignedTrainers(credentials));
    }

    @PutMapping("/{username}/trainers")
    @Operation(summary = "Replace the trainee's trainer assignments")
    public List<TrainerSummaryResponse> replaceTrainers(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @Valid @RequestBody TrainerListUpdateRequest request) {
        Credentials credentials = RestCredentials.fromAuthorization(authorization);
        RestCredentials.requirePathOwner(username, credentials);
        return RestMapper.trainers(gym.replaceTraineeTrainers(credentials, request.trainers()));
    }

    @GetMapping("/{username}/trainings")
    @Operation(summary = "List trainee trainings with optional filters")
    public List<TrainingResponse> trainings(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @RequestParam(name = "periodFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @RequestParam(name = "periodTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @RequestParam(name = "trainerName", required = false) String trainerName,
            @RequestParam(name = "trainingType", required = false) String trainingType) {
        Credentials credentials = RestCredentials.fromAuthorization(authorization);
        RestCredentials.requirePathOwner(username, credentials);
        return gym.findTraineeTrainings(credentials, periodFrom, periodTo, trainerName, trainingType)
                .stream().map(RestMapper::traineeTraining).toList();
    }

    @PatchMapping("/{username}/active")
    @Operation(summary = "Change the trainee active state")
    public ResponseEntity<Void> setActive(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @Valid @RequestBody ActiveStateRequest request) {
        Credentials credentials = RestCredentials.fromAuthorization(authorization);
        RestCredentials.requirePathOwner(username, credentials);
        gym.setTraineeActive(credentials, request.active());
        return ResponseEntity.ok().build();
    }
}
