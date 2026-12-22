package com.epam.gym.repository;

import com.epam.gym.repository.impl.*;
import com.epam.gym.model.Role;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.TrainingType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static com.epam.gym.repository.PersistenceTestSupport.injectEntityManager;
import static com.epam.gym.repository.PersistenceTestSupport.query;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JpaProfileRepositoriesTest {
    private final EntityManager manager = mock(EntityManager.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JpaTrainingTypeRepository types = new JpaTrainingTypeRepository();
    private final JpaTraineeRepository trainees = new JpaTraineeRepository(encoder);
    private final JpaTrainerRepository trainers = new JpaTrainerRepository(encoder, types);

    JpaProfileRepositoriesTest() {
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
            var record = invocation.<Trainee>getArgument(0);
            record.setUserId(42L);
            assertNull(record.getPassword());
            when(manager.find(Trainee.class, 42L)).thenReturn(record);
            query(manager, Trainee.class, List.of(record));
            return null;
        }).when(manager).persist(any(Trainee.class));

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
        var record = new Trainee();
        record.setUserId(42L);
        var original = new Trainee();
        original.setUsername("original");
        record.initializeAccount(original, "hash");
        when(manager.find(Trainee.class, 42L)).thenReturn(record);

        var update = new Trainee();
        update.setUserId(42L);
        update.setAddress("New address");
        update.setUsername("ignored");
        update.setPassword("ignored");
        var saved = trainees.update(update);
        assertEquals("New address", saved.getAddress());
        assertEquals("original", saved.getUsername());
        assertNull(record.getPassword());
        trainees.deleteById(42L);
        verify(manager).remove(record);

        assertThrows(IllegalArgumentException.class, () -> trainees.findById(0L));
        assertThrows(IllegalArgumentException.class, () -> trainees.create(update));
        assertThrows(NoSuchElementException.class, () -> trainees.deleteById(99L));
    }

    @Test
    void resolvesCatalogEntriesAndDoesNotPersistInputTrainingType() {
        var catalogType = new TrainingType();
        catalogType.setName("yoga");
        var typeQuery = query(manager, TrainingType.class, List.of(catalogType));
        var input = new Trainer();
        input.setFirstName("First");
        input.setUsername("trainer");
        input.setPassword("raw");
        var type = new TrainingType();
        type.setName(" Yoga ");
        input.setSpecialization(type);
        when(encoder.encode("raw")).thenReturn("hash");
        doAnswer(invocation -> {
            var record = invocation.<Trainer>getArgument(0);
            record.setUserId(7L);
            assertSame(catalogType, record.getSpecialization());
            assertNull(record.getPassword());
            when(manager.find(Trainer.class, 7L)).thenReturn(record);
            query(manager, Trainer.class, List.of(record));
            return null;
        }).when(manager).persist(any(Trainer.class));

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
        query(manager, TrainingType.class, List.of());
        assertThrows(IllegalArgumentException.class, () -> trainers.create(trainer));
        verify(manager, never()).persist(any());
    }
}
