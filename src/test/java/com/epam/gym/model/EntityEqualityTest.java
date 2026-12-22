package com.epam.gym.model;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.Training;
import com.epam.gym.entity.TrainingType;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class EntityEqualityTest {
    @Test
    void traineesWithSameAssignedIdAreEqualAfterProfileChanges() {
        var original = new Trainee();
        original.setUserId(1L);
        var updated = new Trainee();
        updated.setUserId(1L);
        updated.setAddress("New address");

        assertEquals(original, updated);
        assertEquals(original.hashCode(), updated.hashCode());
    }

    @Test
    void trainersAndTraineesWithSameIdHaveDifferentIdentities() {
        var trainee = new Trainee();
        trainee.setUserId(1L);
        var trainer = new Trainer();
        trainer.setUserId(1L);

        assertNotEquals(trainee, trainer);
        assertNotEquals(trainer, trainee);
    }

    @Test
    void transientEntitiesHaveDistinctIdentities() {
        assertNotEquals(new Trainee(), new Trainee());
        assertNotEquals(new Trainer(), new Trainer());
        assertNotEquals(new Training(), new Training());
    }

    @Test
    void assigningTrainingIdKeepsHashStable() {
        var training = new Training();
        var trainings = new HashSet<Training>();
        trainings.add(training);

        training.setId(1L);

        var sameSession = new Training();
        sameSession.setId(1L);
        assertTrue(trainings.contains(sameSession));

        sameSession.setId(2L);
        assertFalse(trainings.contains(sameSession));
    }

    @Test
    void trainingTypesCompareByName() {
        var first = new TrainingType();
        first.setName("Yoga");
        var second = new TrainingType();
        second.setName("Yoga");

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }
}
