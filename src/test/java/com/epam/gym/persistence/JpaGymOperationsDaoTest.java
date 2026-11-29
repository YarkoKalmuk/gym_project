package com.epam.gym.persistence;

import com.epam.gym.model.TrainingView;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import static com.epam.gym.dao.GymOperationsDao.Role.TRAINEE;
import static com.epam.gym.dao.GymOperationsDao.Role.TRAINER;
import static com.epam.gym.persistence.PersistenceTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JpaGymOperationsDaoTest {
    private final EntityManager manager = mock(EntityManager.class);
    private final JpaGymOperationsDao dao = new JpaGymOperationsDao();

    JpaGymOperationsDaoTest() {
        injectEntityManager(dao, manager);
    }

    @Test
    void usernameLookupAndRoleSpecificHashQueryUseBoundParameters() {
        var usernameQuery = query(manager, Long.class, List.of(1L));
        var hashQuery = query(manager, String.class, List.of("hash"));
        assertTrue(dao.exists("name"));
        assertEquals(Optional.of("hash"), dao.findPasswordHash("name", TRAINEE));
        assertEquals(Optional.of("hash"), dao.findPasswordHash("name", TRAINER));
        verify(usernameQuery).setParameter("username", "name");
        verify(hashQuery, times(2)).setParameter("username", "name");
        verify(manager).createQuery(contains("from TraineeRecord"), eq(String.class));
        verify(manager).createQuery(contains("from TrainerRecord"), eq(String.class));
    }

    @Test
    void requiresExistingHashToReplacePassword() {
        var query = mock(Query.class, RETURNS_SELF);
        when(manager.createQuery(contains("u.passwordHash = :currentHash"))).thenReturn(query);
        when(query.executeUpdate()).thenReturn(1, 0);
        assertTrue(dao.replacePassword("name", "old", "new"));
        assertFalse(dao.replacePassword("name", "old", "new"));
        verify(query, times(2)).setParameter("username", "name");
        verify(query, times(2)).setParameter("currentHash", "old");
        verify(query, times(2)).setParameter("newHash", "new");
    }

    @Test
    void rejectsActiveStateRequestWhenNothingChanged() {
        var query = mock(Query.class, RETURNS_SELF);
        when(manager.createQuery(contains("u.active <> :active"))).thenReturn(query);
        when(query.executeUpdate()).thenReturn(1, 0);
        dao.changeActiveState("name", true);
        assertThrows(IllegalStateException.class, () -> dao.changeActiveState("name", true));
        verify(query, times(2)).setParameter("active", true);
        verify(query, times(2)).setParameter("username", "name");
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

    @Test
    void buildsProfileViewsAndFindsUnassignedTrainers() {
        var trainee = trainee();
        var trainer = trainer(2L);
        doReturn(query(List.of(trainee))).when(manager).createQuery(startsWith("from TraineeRecord"), eq(TraineeRecord.class));
        doReturn(query(List.of(trainer))).when(manager).createQuery(startsWith("from TrainerRecord"), eq(TrainerRecord.class));
        doReturn(query(List.of(trainee))).when(manager).createQuery(startsWith("select p from TrainerAssignment"), eq(TraineeRecord.class));
        doReturn(query(List.of(trainer))).when(manager).createQuery(startsWith("select t from TrainerAssignment"), eq(TrainerRecord.class));
        var available = trainer(3L);
        doReturn(query(List.of(available))).when(manager).createQuery(startsWith("select t from TrainerRecord"), eq(TrainerRecord.class));

        assertEquals(List.of(trainer.toProfile()), dao.traineeProfile("trainee").assignments());
        assertEquals(List.of(trainee.toProfile()), dao.trainerProfile("trainer").assignments());
        assertEquals(List.of(available.toProfile()), dao.unassignedTrainers("trainee"));
    }

    @Test
    void validatesAllTrainerReferencesBeforeMutatingAndReplacesOnlyChangedLinks() {
        var trainee = trainee();
        var retained = trainer(2L);
        var removed = trainer(3L);
        var added = trainer(4L);
        var oldLink = link(trainee, removed);
        var retainedLink = link(trainee, retained);

        doReturn(query(List.of(trainee))).when(manager).createQuery(startsWith("from TraineeRecord"), eq(TraineeRecord.class));
        var trainerQuery = query(List.<TrainerRecord>of());
        when(manager.createQuery(startsWith("from TrainerRecord"), eq(TrainerRecord.class))).thenReturn(trainerQuery);
        when(trainerQuery.getResultList()).thenReturn(List.of());
        assertThrows(NoSuchElementException.class, () -> dao.replaceTrainers("trainee", Set.of("missing")));
        verify(manager, never()).remove(any());
        verify(manager, never()).persist(any());

        when(trainerQuery.getResultList()).thenReturn(List.of(retained), List.of(added));
        query(manager, TrainerAssignment.class, List.of(oldLink, retainedLink));
        doReturn(query(List.of(retained, added))).when(manager).createQuery(startsWith("select t from TrainerAssignment"), eq(TrainerRecord.class));

        var result = dao.replaceTrainers("trainee", Set.of("retained", "added"));

        assertEquals(List.of(retained.toProfile(), added.toProfile()), result);
        verify(manager, times(2)).lock(trainee, LockModeType.PESSIMISTIC_WRITE);
        verify(manager).remove(oldLink);
        verify(manager, never()).remove(retainedLink);
        var captured = ArgumentCaptor.forClass(TrainerAssignment.class);
        verify(manager).persist(captured.capture());
        assertSame(trainee, captured.getValue().trainee);
        assertSame(added, captured.getValue().trainer);
    }

    private static TraineeRecord trainee() {
        var record = new TraineeRecord();
        record.id = 1L;
        return record;
    }

    private static TrainerRecord trainer(long id) {
        var record = new TrainerRecord();
        record.id = id;
        record.specialization = new TrainingTypeRecord();
        return record;
    }

    private static TrainerAssignment link(TraineeRecord trainee, TrainerRecord trainer) {
        var link = new TrainerAssignment();
        link.trainee = trainee;
        link.trainer = trainer;
        return link;
    }
}
