package com.epam.gym.persistence;

import com.epam.gym.model.Training;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "training")
public class TrainingRecord extends DatabaseRecord {
    @ManyToOne(optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    TraineeRecord trainee;

    @ManyToOne(optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    TrainerRecord trainer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "type_id", nullable = false)
    TrainingTypeRecord type;

    @Column(nullable = false)
    String name;

    @Column(name = "training_date", nullable = false)
    LocalDate date;

    @Column(name = "duration_minutes", nullable = false)
    int durationMinutes;

    Training toTraining() {
        var training = new Training();
        training.setId(id);
        training.setTraineeId(trainee.id);
        training.setTrainerId(trainer.id);
        training.setType(type.toType());
        training.setName(name);
        training.setDate(date);
        training.setDurationMinutes(durationMinutes);
        return training;
    }
}
