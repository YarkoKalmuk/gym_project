package com.epam.gym.service;

import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.dto.TrainingTypeResponse;
import com.epam.gym.repository.TrainingTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class TrainingTypeService {
    private final TrainingTypeRepository repository;

    public TrainingTypeService(TrainingTypeRepository repository) {
        this.repository = repository;
    }

    public List<TrainingType> findAll() {
        return repository.findAll();
    }

    public List<TrainingTypeResponse> findAllViews() {
        return repository.findAll().stream().map(type -> new TrainingTypeResponse(type.getName(), type.getId())).toList();
    }
}
