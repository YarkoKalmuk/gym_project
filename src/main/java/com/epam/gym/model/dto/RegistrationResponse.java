package com.epam.gym.model.dto;

public record RegistrationResponse(String username, String password, String token) {
    @Override
    public String toString() {
        return "RegistrationResponse[redacted]";
    }
}
