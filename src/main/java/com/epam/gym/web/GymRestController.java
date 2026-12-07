package com.epam.gym.web;

import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import com.epam.gym.web.dto.ActiveStateRequest;
import com.epam.gym.web.dto.ChangePasswordRequest;
import com.epam.gym.web.dto.CredentialsResponse;
import com.epam.gym.web.dto.TraineeProfileResponse;
import com.epam.gym.web.dto.TraineeRegistrationRequest;
import com.epam.gym.web.dto.TraineeUpdateRequest;
import com.epam.gym.web.dto.TrainerListUpdateRequest;
import com.epam.gym.web.dto.TrainerProfileResponse;
import com.epam.gym.web.dto.TrainerRegistrationRequest;
import com.epam.gym.web.dto.TrainerSummaryResponse;
import com.epam.gym.web.dto.TrainerUpdateRequest;
import com.epam.gym.web.dto.TrainingCreateRequest;
import com.epam.gym.web.dto.TrainingResponse;
import com.epam.gym.web.dto.TrainingTypeResponse;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api")
@Tag(name = "Gym REST API", description = "Trainee, trainer, and training operations")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request",
                content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "Authentication failed",
                content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "404", description = "Requested profile or resource was not found",
                content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Request conflicts with current state",
                content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "500", description = "Unexpected server error",
                content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class)))
})
public class GymRestController {
    private static final String BASIC_PREFIX = "Basic ";
    private final GymFacade gym;

    public GymRestController(GymFacade gym) {
        this.gym = gym;
    }

    @PostMapping("/trainees")
    @Operation(summary = "Register a trainee", description = "Creates a trainee account and returns its generated credentials.")
    public ResponseEntity<CredentialsResponse> registerTrainee(
            @Valid @RequestBody TraineeRegistrationRequest request) {
        var created = gym.createTrainee(RestMapper.toTrainee(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(RestMapper.credentials(created));
    }

    @PostMapping("/trainers")
    @Operation(summary = "Register a trainer", description = "Creates a trainer account and returns its generated credentials.")
    public ResponseEntity<CredentialsResponse> registerTrainer(
            @Valid @RequestBody TrainerRegistrationRequest request) {
        var created = gym.createTrainer(RestMapper.toTrainer(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(RestMapper.credentials(created));
    }

    @GetMapping("/authentication")
    @Operation(summary = "Authenticate a trainee or trainer")
    public ResponseEntity<Void> login(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false)
                                      String authorization) {
        Credentials credentials = credentials(authorization);
        requireAuthenticated(credentials);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/authentication/password")
    @Operation(summary = "Change the authenticated account password")
    public ResponseEntity<Void> changePassword(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ChangePasswordRequest request) {
        gym.changePassword(credentials(authorization), request.newPassword());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/trainees/{username}")
    @Operation(summary = "Get the authenticated trainee profile")
    public TraineeProfileResponse traineeProfile(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        return RestMapper.traineeProfile(gym.findTraineeByUsername(credentials));
    }

    @PutMapping("/trainees/{username}")
    @Operation(summary = "Update the authenticated trainee profile")
    public TraineeProfileResponse updateTrainee(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @Valid @RequestBody TraineeUpdateRequest request) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        return RestMapper.traineeProfile(gym.updateTrainee(credentials, RestMapper.toTrainee(request)));
    }

    @DeleteMapping("/trainees/{username}")
    @Operation(summary = "Delete the authenticated trainee profile")
    public ResponseEntity<Void> deleteTrainee(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        gym.deleteTraineeByUsername(credentials);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/trainers/{username}")
    @Operation(summary = "Get the authenticated trainer profile")
    public TrainerProfileResponse trainerProfile(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        return RestMapper.trainerProfile(gym.findTrainerByUsername(credentials));
    }

    @PutMapping("/trainers/{username}")
    @Operation(summary = "Update the authenticated trainer profile")
    public TrainerProfileResponse updateTrainer(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @Valid @RequestBody TrainerUpdateRequest request) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        return RestMapper.trainerProfile(gym.updateTrainer(credentials, RestMapper.toTrainer(request)));
    }

    @GetMapping("/trainees/{username}/unassigned-trainers")
    @Operation(summary = "List active trainers not assigned to the trainee")
    public List<TrainerSummaryResponse> unassignedTrainers(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        return RestMapper.trainers(gym.findUnassignedTrainers(credentials));
    }

    @PutMapping("/trainees/{username}/trainers")
    @Operation(summary = "Replace the trainee's trainer assignments")
    public List<TrainerSummaryResponse> replaceTrainers(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @Valid @RequestBody TrainerListUpdateRequest request) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        return RestMapper.trainers(gym.replaceTraineeTrainers(credentials, request.trainers()));
    }

    @GetMapping("/trainees/{username}/trainings")
    @Operation(summary = "List trainee trainings with optional filters")
    public List<TrainingResponse> traineeTrainings(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @RequestParam(name = "periodFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @RequestParam(name = "periodTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @RequestParam(name = "trainerName", required = false) String trainerName,
            @RequestParam(name = "trainingType", required = false) String trainingType) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        return gym.findTraineeTrainings(credentials, periodFrom, periodTo, trainerName, trainingType)
                .stream().map(RestMapper::traineeTraining).toList();
    }

    @GetMapping("/trainers/{username}/trainings")
    @Operation(summary = "List trainer trainings with optional filters")
    public List<TrainingResponse> trainerTrainings(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @RequestParam(name = "periodFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @RequestParam(name = "periodTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @RequestParam(name = "traineeName", required = false) String traineeName) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        return gym.findTrainerTrainings(credentials, periodFrom, periodTo, traineeName)
                .stream().map(RestMapper::trainerTraining).toList();
    }

    @PostMapping("/trainings")
    @Operation(summary = "Add a training for the authenticated participant")
    public ResponseEntity<Void> addTraining(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody TrainingCreateRequest request) {
        gym.addTraining(credentials(authorization), request.traineeUsername(), request.trainerUsername(),
                request.trainingName(), request.trainingDate(), null, request.trainingDuration());
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/trainees/{username}/active")
    @Operation(summary = "Change the trainee active state")
    public ResponseEntity<Void> setTraineeActive(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @Valid @RequestBody ActiveStateRequest request) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        gym.setTraineeActive(credentials, request.active());
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/trainers/{username}/active")
    @Operation(summary = "Change the trainer active state")
    public ResponseEntity<Void> setTrainerActive(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("username") String username,
            @Valid @RequestBody ActiveStateRequest request) {
        Credentials credentials = credentials(authorization);
        requirePathOwner(username, credentials);
        gym.setTrainerActive(credentials, request.active());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/training-types")
    @Operation(summary = "List the fixed training type catalog")
    public List<TrainingTypeResponse> trainingTypes(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        requireAuthenticated(credentials(authorization));
        return gym.trainingTypes().stream().map(RestMapper::trainingType).toList();
    }

    private void requireAuthenticated(Credentials credentials) {
        if (!gym.matchesAny(credentials)) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }

    private static void requirePathOwner(String username, Credentials credentials) {
        if (!Objects.equals(username, credentials.username())) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }

    private static Credentials credentials(String authorization) {
        if (authorization == null || !authorization.startsWith(BASIC_PREFIX)) {
            throw new SecurityException("Authentication is required");
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(authorization.substring(BASIC_PREFIX.length())),
                    StandardCharsets.UTF_8);
            int separator = decoded.indexOf(':');
            if (separator < 1 || separator == decoded.length() - 1) {
                throw new IllegalArgumentException("Invalid Basic authorization value");
            }
            return new Credentials(decoded.substring(0, separator), decoded.substring(separator + 1));
        } catch (IllegalArgumentException exception) {
            throw new SecurityException("Invalid credentials or access denied");
        }
    }
}
