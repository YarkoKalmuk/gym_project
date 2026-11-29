package com.epam.gym.dao;

import com.epam.gym.model.ProfileView;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.TrainingView;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface GymOperationsDao {
    enum Role { TRAINEE, TRAINER }

    Optional<String> findPasswordHash(String username, Role role);

    boolean replacePassword(String username, String currentHash, String newHash);

    ProfileView<Trainee, Trainer> traineeProfile(String username);

    ProfileView<Trainer, Trainee> trainerProfile(String username);

    void changeActiveState(String username, boolean active);

    List<TrainingView> trainings(String username, Role role, LocalDate from, LocalDate to,
                                 String counterpartName, String type);

    List<Trainer> unassignedTrainers(String traineeUsername);

    List<Trainer> replaceTrainers(String traineeUsername, Set<String> trainerUsernames);
}
