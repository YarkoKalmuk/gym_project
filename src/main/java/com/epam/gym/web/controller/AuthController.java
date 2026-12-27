package com.epam.gym.web.controller;

import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import com.epam.gym.model.Role;
import com.epam.gym.model.dto.ChangePasswordRequest;
import com.epam.gym.model.dto.LoginRequest;
import com.epam.gym.model.dto.TokenResponse;
import com.epam.gym.metrics.GymMetrics;
import com.epam.gym.security.JwtService;
import com.epam.gym.security.LoginAttemptService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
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
        @ApiResponse(responseCode = "429", description = "Login blocked for 5 minutes after 3 failed attempts", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Request conflicts with current state", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class))),
        @ApiResponse(responseCode = "500", description = "Unexpected server error", content = @Content(schema = @Schema(implementation = com.epam.gym.model.dto.ErrorResponse.class)))
})
public class AuthController {
    private final GymFacade gym;
    private final GymMetrics metrics;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttempts;

    public AuthController(GymFacade gym, GymMetrics metrics, AuthenticationManager authenticationManager,
                          JwtService jwtService, LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
        this.gym = gym;
        this.metrics = metrics;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Authenticate a trainee or trainer",
            description = "Checks the username and password and returns a bearer token.")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        if (loginAttempts.isBlocked(request.username())) {
            throw new LockedException("Too many failed logins");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
        } catch (BadCredentialsException e) {
            loginAttempts.loginFailed(request.username());
            throw e;
        }
        loginAttempts.loginSucceeded(request.username());
        String authority = authentication.getAuthorities().iterator().next().getAuthority();
        Role role = Role.valueOf(authority.substring("ROLE_".length()));
        metrics.authenticationSucceeded();
        return new TokenResponse(jwtService.issue(authentication.getName(), role));
    }

    @PutMapping("/password")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Change the authenticated account password",
            description = "Requires the current password in addition to the bearer token.")
    public ResponseEntity<Void> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request) {
        gym.changePassword(new Credentials(authentication.getName(), request.oldPassword()),
                request.newPassword());
        return ResponseEntity.ok().build();
    }
}
