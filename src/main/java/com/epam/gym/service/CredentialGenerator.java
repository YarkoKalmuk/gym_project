package com.epam.gym.service;

import com.epam.gym.dao.TraineeDao;
import com.epam.gym.dao.TrainerDao;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.HashSet;

@Component
public class CredentialGenerator {
    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private final SecureRandom random = new SecureRandom();
    private final TraineeDao traineeDao;
    private final TrainerDao trainerDao;

    public CredentialGenerator(TraineeDao traineeDao, TrainerDao trainerDao) {
        this.traineeDao = traineeDao;
        this.trainerDao = trainerDao;
    }

    public String generateUsername(String firstName, String lastName) {
        if (firstName == null || firstName.isBlank() || lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("First name and last name are required to generate a username");
        }
        var existing = new HashSet<String>();
        traineeDao.findAll().forEach(user -> existing.add(user.getUsername()));
        trainerDao.findAll().forEach(user -> existing.add(user.getUsername()));
        String base = firstName.strip() + "." + lastName.strip();
        String candidate = base;
        int suffix = 1;
        while (existing.contains(candidate)) candidate = base + suffix++;
        return candidate;
    }

    public String generatePassword() {
        var password = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            password.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
        }
        return password.toString();
    }
}
