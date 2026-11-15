package com.epam.gym.service;

import com.epam.gym.dao.impl.InMemoryTraineeDao;
import com.epam.gym.dao.impl.InMemoryTrainerDao;
import com.epam.gym.model.Trainee;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;

class CredentialGeneratorTest {
    private final InMemoryTraineeDao trainees = new InMemoryTraineeDao(new HashMap<>());
    private final CredentialGenerator generator = new CredentialGenerator(trainees, new InMemoryTrainerDao(new HashMap<>()));

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void requiresBothNames(String name) {
        assertThrows(IllegalArgumentException.class, () -> generator.generateUsername(name, "Smith"));
        assertThrows(IllegalArgumentException.class, () -> generator.generateUsername("John", name));
    }

    @Test
    void trimsNamesAndFindsFirstFreeSuffix() {
        var first = new Trainee();
        first.setUsername("John.Smith");
        trainees.create(first);
        var third = new Trainee();
        third.setUsername("John.Smith2");
        trainees.create(third);
        assertEquals("John.Smith1", generator.generateUsername(" John ", " Smith "));
    }
}
