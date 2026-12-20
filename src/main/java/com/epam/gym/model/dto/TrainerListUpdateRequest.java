package com.epam.gym.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record TrainerListUpdateRequest(
        @NotNull List<@NotBlank String> trainers) {
}
