package com.epam.gym.persistence;

import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.TrainingType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static com.epam.gym.persistence.PersistenceTestSupport.injectEntityManager;
import static com.epam.gym.persistence.PersistenceTestSupport.query;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JpaProfileDaosTest {
    private final EntityManager manager = mock(EntityManager.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final TrainingTypeLookup types = new TrainingTypeLookup();
    private final JpaTraineeDao trainees = new JpaTraineeDao(encoder);
    private final JpaTrainerDao trainers = new JpaTrainerDao(encoder, types);

    JpaProfileDaosTest() {
        injectEntityManager(trainees, manager);
        injectEntityManager(trainers, manager);
        injectEntityManager(types, manager);
    }

    @Test
    void persistsTraineeWithSeparateAccountAndReturnsPasswordOnlyAtCreation() {
        var input = new Trainee();
        input.setFirstName("First");
        input.setLastName("Last");
        input.setUsername("example");
        input.setPassword("raw");
        input.setActive(true);
        input.setDateOfBirth(LocalDate.of(2000, 1, 1));
        input.setAddress("Address");
        when(encoder.encode("raw")).thenReturn("hash");
        doAnswer(invocation -> {
            var record = invocation.<TraineeRecord>getArgument(0);
            record.id = 42L;
            assertEquals("hash", record.account.passwordHash);
            when(manager.find(TraineeRecord.class, 42L)).thenReturn(record);
            query(manager, TraineeRecord.class, List.of(record));
            return null;
        }).when(manager).persist(any(TraineeRecord.class));

        var created = trainees.create(input);
        assertEquals(42L, created.getUserId());
        assertEquals("raw", created.getPassword());
        var saved = trainees.findById(42L).orElseThrow();
        assertEquals("First", saved.getFirstName());
        assertEquals("example", saved.getUsername());
        assertEquals(input.getDateOfBirth(), saved.getDateOfBirth());
        assertEquals("Address", saved.getAddress());
        assertTrue(saved.isActive());
        assertNull(saved.getPassword());
        assertEquals(List.of(saved), trainees.findAll());
    }

    @Test
    void traineeUpdatesKeepCredentialsAndDeletionRemovesManagedRecord() {
        var record = new TraineeRecord();
        record.id = 42L;
        record.account.username = "original";
        record.account.passwordHash = "hash";
        when(manager.find(TraineeRecord.class, 42L)).thenReturn(record);

        var update = new Trainee();
        update.setUserId(42L);
        update.setAddress("New address");
        update.setUsername("ignored");
        update.setPassword("ignored");
        var saved = trainees.update(update);
        assertEquals("New address", saved.getAddress());
        assertEquals("original", saved.getUsername());
        assertEquals("hash", record.account.passwordHash);
        trainees.deleteById(42L);
        verify(manager).remove(record);

        assertThrows(IllegalArgumentException.class, () -> trainees.findById(0L));
        assertThrows(IllegalArgumentException.class, () -> trainees.create(update));
        assertThrows(NoSuchElementException.class, () -> trainees.deleteById(99L));
    }

    @Test
    void resolvesCatalogEntriesAndDoesNotPersistInputTrainingType() {
        var catalogType = new TrainingTypeRecord();
        catalogType.name = "yoga";
        var typeQuery = query(manager, TrainingTypeRecord.class, List.of(catalogType));
        var input = new Trainer();
        input.setFirstName("First");
        input.setUsername("trainer");
        input.setPassword("raw");
        var type = new TrainingType();
        type.setName(" Yoga ");
        input.setSpecialization(type);
        when(encoder.encode("raw")).thenReturn("hash");
        doAnswer(invocation -> {
            var record = invocation.<TrainerRecord>getArgument(0);
            record.id = 7L;
            assertSame(catalogType, record.specialization);
            assertEquals("hash", record.account.passwordHash);
            when(manager.find(TrainerRecord.class, 7L)).thenReturn(record);
            query(manager, TrainerRecord.class, List.of(record));
            return null;
        }).when(manager).persist(any(TrainerRecord.class));

        var created = trainers.create(input);
        assertEquals("raw", created.getPassword());
        assertEquals("yoga", created.getSpecialization().getName());
        verify(typeQuery).setParameter("name", "yoga");
        var saved = trainers.findById(7L).orElseThrow();
        assertNull(saved.getPassword());
        assertEquals(List.of(saved), trainers.findAll());
        saved.setLastName("Updated");
        assertEquals("Updated", trainers.update(saved).getLastName());
        assertThrows(IllegalArgumentException.class, () -> trainers.create(saved));
        assertThrows(IllegalArgumentException.class, () -> trainers.findById(null));
    }

    @Test
    void rejectsMissingOrUnknownSpecializationBeforeInsert() {
        assertThrows(IllegalArgumentException.class, () -> trainers.create(new Trainer()));
        var trainer = new Trainer();
        var unknown = new TrainingType();
        unknown.setName("unknown");
        trainer.setSpecialization(unknown);
        query(manager, TrainingTypeRecord.class, List.of());
        assertThrows(IllegalArgumentException.class, () -> trainers.create(trainer));
        verify(manager, never()).persist(any());
    }
}
