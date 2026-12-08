package com.epam.gym.web.controller;

import com.epam.gym.facade.GymFacade;
import com.epam.gym.web.dto.ChangePasswordRequest;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/authentication")
@Tag(name = "Authentication")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "Authentication failed", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Request conflicts with current state", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "500", description = "Unexpected server error", content = @Content(schema = @Schema(implementation = com.epam.gym.web.dto.ErrorResponse.class)))
})
public class AuthController {
    private final GymFacade gym;

    public AuthController(GymFacade gym) {
        this.gym = gym;
    }

    @GetMapping
    @Operation(summary = "Authenticate a trainee or trainer")
    public ResponseEntity<Void> login(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        if (!gym.matchesAny(RestCredentials.fromAuthorization(authorization))) {
            throw new SecurityException("Invalid credentials or access denied");
        }
        return ResponseEntity.ok().build();
    }

    @PutMapping("/password")
    @Operation(summary = "Change the authenticated account password")
    public ResponseEntity<Void> changePassword(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ChangePasswordRequest request) {
        gym.changePassword(RestCredentials.fromAuthorization(authorization), request.newPassword());
        return ResponseEntity.ok().build();
    }
}
