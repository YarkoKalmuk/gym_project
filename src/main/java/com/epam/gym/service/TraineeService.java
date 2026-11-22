package com.epam.gym.service;

import com.epam.gym.dao.TraineeDao;
import com.epam.gym.model.Trainee;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class TraineeService {
    private final TraineeDao dao;
    private final CredentialGenerator credentials;

    public TraineeService(TraineeDao dao, CredentialGenerator credentials) {
        this.dao = dao;
        this.credentials = credentials;
    }

    public Trainee create(Trainee profile) {
        if (profile == null || profile.getUserId() != null) {
            throw new IllegalArgumentException("New profile must be non-null and have no ID");
        }
        profile.setUsername(credentials.generateUsername(profile.getFirstName(), profile.getLastName()));
        profile.setPassword(credentials.generatePassword());
        return dao.create(profile);
    }

    public Trainee update(Trainee profile) {
        var existing = findById(profile.getUserId());
        profile.setUsername(existing.getUsername());
        profile.setPassword(existing.getPassword());
        return dao.update(profile);
    }

    public Trainee findById(Long id) {
        return dao.findById(id).orElseThrow(() -> new NoSuchElementException("Trainee not found: " + id));
    }

    public List<Trainee> findAll() {
        return dao.findAll();
    }

    public void deleteById(Long id) {
        dao.deleteById(id);
    }
}
