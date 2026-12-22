package com.epam.gym.model.dto;

import jakarta.validation.constraints.NotNull;

public record ActiveStateRequest(@NotNull Boolean active) {
}
