package com.epam.gym.repository;

import com.epam.gym.repository.impl.*;
import com.epam.gym.model.Role;

import com.epam.gym.entity.Training;
import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.Trainer;
import com.epam.gym.entity.TrainingType;
import com.epam.gym.model.TrainingView;
import jakarta.persistence.EntityManager;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static com.epam.gym.repository.PersistenceTestSupport.injectEntityManager;
import static com.epam.gym.repository.PersistenceTestSupport.query;
import static com.epam.gym.model.Role.TRAINEE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JpaTrainingRepositoryTest {
    private final EntityManager manager = mock(EntityManager.class);
    private final JpaTrainingTypeRepository types = new JpaTrainingTypeRepository();
    private final JpaTrainingRepository dao = new JpaTrainingRepository(types);

    JpaTrainingRepositoryTest() {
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
    void persistsTrainingWithValidatedReferences() {
        var trainee = new Trainee();
        trainee.setUserId(1L);
        var trainer = new Trainer();
        trainer.setUserId(2L);
        var type = new TrainingType();
        type.setName("yoga");
        when(manager.find(Trainee.class, 1L)).thenReturn(trainee);
        when(manager.find(Trainer.class, 2L)).thenReturn(trainer);
        query(manager, TrainingType.class, List.of(type));
        doAnswer(invocation -> {
            var record = invocation.<Training>getArgument(0);
            record.setId(3L);
            assertEquals(trainee.getUserId(), record.getTraineeId());
            assertEquals(trainer.getUserId(), record.getTrainerId());
            assertSame(type, record.getType());
            when(manager.find(Training.class, 3L)).thenReturn(record);
            query(manager, Training.class, List.of(record));
            return null;
        }).when(manager).persist(any(Training.class));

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
    @Test
    void trainingFiltersAreBoundSeparatelyFromQueryText() {
        var query = query(manager, TrainingView.class, List.of());
        var date = LocalDate.of(2026, 1, 15);
        String suppliedName = "O'Neil";
        assertTrue(dao.trainings("name", TRAINEE, date, date, suppliedName, "Yoga").isEmpty());

        var hql = ArgumentCaptor.forClass(String.class);
        verify(manager).createQuery(hql.capture(), eq(TrainingView.class));
        assertFalse(hql.getValue().contains(suppliedName));
        assertTrue(hql.getValue().contains("trainee.username"));
        assertTrue(hql.getValue().contains("trainer.firstName"));
        verify(query).setParameter("username", "name");
        verify(query).setParameter("fromDate", date);
        verify(query).setParameter("toDate", date);
        verify(query).setParameter("name", "o'neil");
        verify(query).setParameter("type", "yoga");
    }

}
