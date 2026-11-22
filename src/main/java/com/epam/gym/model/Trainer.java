package com.epam.gym.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Trainer extends User {
    private Long userId;
    private TrainingType specialization;

    public Trainer() {
    }
}
