package com.epam.gym.dao;

import com.epam.gym.model.Training;

import java.util.List;
import java.util.Optional;

public interface TrainingDao {
    Training create(Training entity);

    Optional<Training> findById(Long id);

    List<Training> findAll();
}
