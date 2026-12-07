package com.epam.gym.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record TrainerListUpdateRequest(
        @NotNull List<@NotBlank String> trainers) {
}
