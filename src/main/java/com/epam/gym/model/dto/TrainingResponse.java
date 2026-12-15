package com.epam.gym.model.dto;

import java.time.LocalDate;

public record TrainingResponse(String trainingName, LocalDate trainingDate, String trainingType,
                               int trainingDuration, String counterpartName) {
}
