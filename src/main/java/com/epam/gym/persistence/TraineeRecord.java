package com.epam.gym.persistence;

import com.epam.gym.model.Trainee;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "trainee")
public class TraineeRecord extends ProfileRecord {
    @Column(name = "date_of_birth")
    LocalDate dateOfBirth;

    String address;

    @OneToMany(mappedBy = "trainee", cascade = CascadeType.REMOVE)
    private List<TrainingRecord> trainings = new ArrayList<>();

    @OneToMany(mappedBy = "trainee", cascade = CascadeType.REMOVE)
    private List<TrainerAssignment> assignments = new ArrayList<>();

    void update(Trainee profile) {
        updateAccount(profile);
        dateOfBirth = profile.getDateOfBirth();
        address = profile.getAddress();
    }

    Trainee toProfile() {
        var trainee = new Trainee();
        trainee.setUserId(id);
        copyAccountTo(trainee);
        trainee.setDateOfBirth(dateOfBirth);
        trainee.setAddress(address);
        return trainee;
    }
}
