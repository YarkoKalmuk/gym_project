package com.epam.gym.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "training")
@Getter
@Setter
public class Training {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "training_sequence")
    @SequenceGenerator(name = "training_sequence", sequenceName = "training_seq", allocationSize = 25)
    private Long id;
    @Transient
    private Long traineeId;
    @ManyToOne(optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee trainee;
    @Transient
    private Long trainerId;
    @ManyToOne(optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private Trainer trainer;
    @Column(nullable = false)
    private String name;
    @ManyToOne(optional = false)
    @JoinColumn(name = "type_id", nullable = false)
    private TrainingType type;
    @Column(name = "training_date", nullable = false)
    private LocalDate date;
    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    public Training() {
    }

    public Training(Training details, Trainee trainee, Trainer trainer, TrainingType type) {
        this.trainee = trainee;
        this.trainer = trainer;
        this.type = type;
        this.name = details.getName();
        this.date = details.getDate();
        this.durationMinutes = details.getDurationMinutes();
    }

    public Long getTraineeId() {
        return trainee == null ? traineeId : trainee.getUserId();
    }

    public Long getTrainerId() {
        return trainer == null ? trainerId : trainer.getUserId();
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
