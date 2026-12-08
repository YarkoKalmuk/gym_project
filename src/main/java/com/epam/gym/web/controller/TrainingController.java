package com.epam.gym.web.controller;

import com.epam.gym.facade.GymFacade;
import com.epam.gym.web.dto.TrainingCreateRequest;
import com.epam.gym.web.dto.TrainingTypeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Training")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "Authentication failed", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "404", description = "Participant or resource was not found", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Request conflicts with current state", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "500", description = "Unexpected server error", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class)))
})
public class TrainingController {
    private final GymFacade gym;

    public TrainingController(GymFacade gym) {
        this.gym = gym;
    }

    @PostMapping("/trainings")
    @Operation(summary = "Add a training for the authenticated participant")
    public ResponseEntity<Void> addTraining(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody TrainingCreateRequest request) {
        gym.addTraining(RestCredentials.fromAuthorization(authorization), request.traineeUsername(),
                request.trainerUsername(), request.trainingName(), request.trainingDate(), null,
                request.trainingDuration());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/training-types")
    @Operation(summary = "List the fixed training type catalog")
    public List<TrainingTypeResponse> trainingTypes(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        if (!gym.matchesAny(RestCredentials.fromAuthorization(authorization))) {
            throw new SecurityException("Invalid credentials or access denied");
        }
        return gym.trainingTypes().stream().map(RestMapper::trainingType).toList();
    }
}
