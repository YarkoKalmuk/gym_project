package com.epam.gym.persistence;

import com.epam.gym.model.TrainingType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "training_type")
public class TrainingTypeRecord extends DatabaseRecord {
    @Column(nullable = false, unique = true)
    String name;

    TrainingType toType() {
        var type = new TrainingType();
        type.setName(name);
        return type;
    }
}
