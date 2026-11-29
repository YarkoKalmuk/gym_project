package com.epam.gym.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "trainee_trainer", uniqueConstraints = @UniqueConstraint(columnNames = {"trainee_id", "trainer_id"}))
public class TrainerAssignment extends DatabaseRecord {
    @ManyToOne(optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    TraineeRecord trainee;

    @ManyToOne(optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    TrainerRecord trainer;
}
