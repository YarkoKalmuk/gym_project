package com.epam.gym.service;

import com.epam.gym.dao.TrainingDao;
import com.epam.gym.model.Training;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class TrainingService {
    private final TrainingDao trainingDao;
    public TrainingService(TrainingDao trainingDao) {
        this.trainingDao = trainingDao;
    }

    public Training create(Training training) {
        return trainingDao.create(training);
    }

    public Training findById(Long id) {
        return trainingDao.findById(id).orElseThrow(
                () -> new NoSuchElementException("Training not found: " + id));
    }

    public List<Training> findAll() {
        return trainingDao.findAll();
    }
}
