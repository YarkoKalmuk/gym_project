package com.epam.gym.repository;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;

import java.util.List;
import java.util.Optional;


public interface TrainerRepository {
    Trainer create(Trainer entity);

    Optional<Trainer> findById(Long id);

    List<Trainer> findAll();

    Trainer update(Trainer entity);

    Trainer requireByUsername(String username);

    List<Trainee> assignedTrainees(Long trainerId);

    List<Trainer> unassignedTrainers(Long traineeId);
}
