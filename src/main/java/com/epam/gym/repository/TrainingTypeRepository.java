package com.epam.gym.repository;

import com.epam.gym.entity.TrainingType;

import java.util.List;

public interface TrainingTypeRepository {
    List<TrainingType> findAll();

    TrainingType require(TrainingType type);
}
