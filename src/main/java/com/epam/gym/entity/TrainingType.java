package com.epam.gym.entity;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "training_type")
@EqualsAndHashCode(of = "name")
@Getter
@Setter
public class TrainingType {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "training_type_sequence")
    @SequenceGenerator(name = "training_type_sequence", sequenceName = "training_type_seq", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    public TrainingType() {
    }
}
