package com.epam.gym.model;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class Training {
    private Long id;
    private Long traineeId;
    private Long trainerId;
    private String name;
    private TrainingType type;
    private LocalDate date;
    private int durationMinutes;

    public Training() {
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        return id != null && id.equals(((Training) other).id);
    }

    @Override
    public int hashCode() {
        // IDs are assigned after construction, so the hash must stay stable.
        return getClass().hashCode();
    }
}
