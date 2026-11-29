package com.epam.gym.persistence;

import com.epam.gym.model.Training;
import com.epam.gym.model.TrainingType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static com.epam.gym.persistence.PersistenceTestSupport.injectEntityManager;
import static com.epam.gym.persistence.PersistenceTestSupport.query;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JpaTrainingDaoTest {
    private final EntityManager manager = mock(EntityManager.class);
    private final TrainingTypeLookup types = new TrainingTypeLookup();
    private final JpaTrainingDao dao = new JpaTrainingDao(types);

    JpaTrainingDaoTest() {
        injectEntityManager(types, manager);
        injectEntityManager(dao, manager);
    }

    @Test
    void validatesTrainingBeforePersisting() {
        assertThrows(IllegalArgumentException.class, () -> dao.create(null));
        assertThrows(IllegalArgumentException.class, () -> dao.create(new Training()));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(0L));

        var input = validTraining();
        input.setTraineeId(null);
        assertThrows(IllegalArgumentException.class, () -> dao.create(input));
        input.setTraineeId(1L);
        assertThrows(NoSuchElementException.class, () -> dao.create(input));
        verify(manager, never()).persist(any());
    }

    @Test
    void persistsResolvedReferencesAndMapsResult() {
        var trainee = new TraineeRecord();
        trainee.id = 1L;
        var trainer = new TrainerRecord();
        trainer.id = 2L;
        var type = new TrainingTypeRecord();
        type.name = "yoga";
        when(manager.find(TraineeRecord.class, 1L)).thenReturn(trainee);
        when(manager.find(TrainerRecord.class, 2L)).thenReturn(trainer);
        query(manager, TrainingTypeRecord.class, List.of(type));
        doAnswer(invocation -> {
            var record = invocation.<TrainingRecord>getArgument(0);
            record.id = 3L;
            assertSame(trainee, record.trainee);
            assertSame(trainer, record.trainer);
            assertSame(type, record.type);
            when(manager.find(TrainingRecord.class, 3L)).thenReturn(record);
            query(manager, TrainingRecord.class, List.of(record));
            return null;
        }).when(manager).persist(any(TrainingRecord.class));

        var input = validTraining();
        var created = dao.create(input);
        assertEquals(3L, created.getId());
        assertEquals(1L, created.getTraineeId());
        assertEquals(2L, created.getTrainerId());
        assertEquals("yoga", created.getType().getName());
        assertEquals(input.getDate(), created.getDate());
        assertEquals("Session", created.getName());
        assertEquals(30, created.getDurationMinutes());
        assertEquals(created, dao.findById(3L).orElseThrow());
        assertEquals(List.of(created), dao.findAll());
    }

    private static Training validTraining() {
        var input = new Training();
        input.setTraineeId(1L);
        input.setTrainerId(2L);
        input.setName("Session");
        input.setDate(LocalDate.of(2026, 1, 15));
        input.setDurationMinutes(30);
        var type = new TrainingType();
        type.setName("yoga");
        input.setType(type);
        return input;
    }
}
