package com.epam.gym.service;

import com.epam.gym.dao.TrainerDao;
import com.epam.gym.model.Trainer;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class TrainerService {
    private final TrainerDao dao;
    private final CredentialGenerator credentials;

    public TrainerService(TrainerDao dao, CredentialGenerator credentials) {
        this.dao = dao;
        this.credentials = credentials;
    }

    public Trainer create(Trainer profile) {
        if (profile == null || profile.getUserId() != null) {
            throw new IllegalArgumentException("New profile must be non-null and have no ID");
        }
        profile.setUsername(credentials.generateUsername(profile.getFirstName(), profile.getLastName()));
        profile.setPassword(credentials.generatePassword());
        return dao.create(profile);
    }

    public Trainer update(Trainer profile) {
        var existing = findById(profile.getUserId());
        profile.setUsername(existing.getUsername());
        profile.setPassword(existing.getPassword());
        return dao.update(profile);
    }

    public Trainer findById(Long id) {
        return dao.findById(id).orElseThrow(() -> new NoSuchElementException("Trainer not found: " + id));
    }

    public List<Trainer> findAll() {
        return dao.findAll();
    }
}
