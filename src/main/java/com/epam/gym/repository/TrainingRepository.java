package com.epam.gym.repository;

import com.epam.gym.model.Role;

import com.epam.gym.entity.Training;
import com.epam.gym.model.TrainingView;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TrainingRepository {
    Training create(Training entity);

    Optional<Training> findById(Long id);

    List<Training> findAll();

    List<TrainingView> trainings(String username, Role role, LocalDate from, LocalDate to,
                                 String counterpartName, String type);
}
