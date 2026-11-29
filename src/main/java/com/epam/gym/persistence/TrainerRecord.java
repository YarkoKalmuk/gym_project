package com.epam.gym.persistence;

import com.epam.gym.model.Trainer;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "trainer")
public class TrainerRecord extends ProfileRecord {
    @ManyToOne(optional = false)
    @JoinColumn(name = "specialization_id", nullable = false)
    TrainingTypeRecord specialization;

    Trainer toProfile() {
        var trainer = new Trainer();
        trainer.setUserId(id);
        copyAccountTo(trainer);
        trainer.setSpecialization(specialization.toType());
        return trainer;
    }
}
