package com.epam.gym.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record TrainerUpdateRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotNull Boolean active) {
}
