package com.epam.gym.model.dto;

import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(@NotBlank String oldPassword, @NotBlank String newPassword) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[redacted]";
    }
}
