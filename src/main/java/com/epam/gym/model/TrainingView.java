package com.epam.gym.model;

import java.time.LocalDate;

public record TrainingView(Long id, String name, String type, LocalDate date, int durationMinutes,
                           String traineeName, String trainerName) {
}
