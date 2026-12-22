package com.epam.gym.repository;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;

import java.util.List;
import java.util.Optional;

public interface TraineeRepository {
    Trainee create(Trainee entity);

    Optional<Trainee> findById(Long id);

    List<Trainee> findAll();

    Trainee update(Trainee entity);

    void deleteById(Long id);

    Trainee requireByUsername(String username);

    List<Trainer> assignedTrainers(Long traineeId);

    void replaceTrainers(Trainee trainee, List<Trainer> trainers);
}
