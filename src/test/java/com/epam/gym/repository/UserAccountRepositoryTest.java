package com.epam.gym.repository;

import com.epam.gym.repository.impl.*;
import com.epam.gym.model.Role;

import com.epam.gym.entity.Trainee;
import com.epam.gym.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.epam.gym.model.Role.TRAINEE;
import static com.epam.gym.model.Role.TRAINER;
import static com.epam.gym.repository.PersistenceTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserAccountRepositoryTest {
    private final EntityManager manager = mock(EntityManager.class);
    private final JpaUserAccountRepository dao = new JpaUserAccountRepository();

    UserAccountRepositoryTest() {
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
        verify(manager).createQuery(contains("from Trainee"), eq(String.class));
        verify(manager).createQuery(contains("from Trainer"), eq(String.class));
    }

    @Test
    void supportsRoleAgnosticPasswordLookupAndRoleSpecificRegistrationGuard() {
        var hashQuery = query(manager, String.class, List.of("hash"));
        var profileQuery = query(manager, Long.class, List.of(1L));

        assertEquals(Optional.of("hash"), dao.findPasswordHash("name"));
        assertTrue(dao.existsInRole("name", TRAINEE));
        assertTrue(dao.existsInRole("name", TRAINER));

        verify(hashQuery).setParameter("username", "name");
        verify(profileQuery, times(2)).setParameter("username", "name");
        verify(manager).createQuery(contains("from User"), eq(String.class));
        verify(manager).createQuery(contains("from Trainee"), eq(Long.class));
        verify(manager).createQuery(contains("from Trainer"), eq(Long.class));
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
        var account = new Trainee();
        var query = query(manager, User.class, List.of(account));
        dao.changeActiveState("name", true);
        assertTrue(account.isActive());
        assertThrows(IllegalStateException.class, () -> dao.changeActiveState("name", true));
        verify(manager, times(2)).refresh(account, LockModeType.PESSIMISTIC_WRITE);
        verify(query, times(2)).setParameter("username", "name");
    }

    @Test
    void findsAccountInTraineeThenTrainerTableOrReturnsEmpty() {
        var traineeQuery = query(List.<Object[]>of());
        var trainerQuery = query(List.<Object[]>of(new Object[] {"coach", "hash", true}));
        when(manager.createQuery(contains("from Trainee"), eq(Object[].class))).thenReturn(traineeQuery);
        when(manager.createQuery(contains("from Trainer"), eq(Object[].class))).thenReturn(trainerQuery);

        assertEquals(new com.epam.gym.model.UserAccount("coach", "hash", TRAINER, true),
                dao.findAccount("coach").orElseThrow());
        verify(traineeQuery).setParameter("username", "coach");
        verify(trainerQuery).setParameter("username", "coach");

        when(trainerQuery.getResultList()).thenReturn(List.of());
        assertTrue(dao.findAccount("coach").isEmpty());

        when(traineeQuery.getResultList()).thenReturn(List.<Object[]>of(new Object[] {"kim", "h2", false}));
        assertEquals(new com.epam.gym.model.UserAccount("kim", "h2", TRAINEE, false),
                dao.findAccount("kim").orElseThrow());
    }
}
