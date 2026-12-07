package com.epam.gym.web.dto;

import jakarta.validation.constraints.NotNull;

public record ActiveStateRequest(@NotNull Boolean active) {
}
