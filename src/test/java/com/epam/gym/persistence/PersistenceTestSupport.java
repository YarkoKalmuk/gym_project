package com.epam.gym.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

final class PersistenceTestSupport {
    private PersistenceTestSupport() {
    }

    static void injectEntityManager(Object dao, EntityManager entityManager) {
        try {
            var field = dao.getClass().getDeclaredField("entityManager");
            field.setAccessible(true);
            field.set(dao, entityManager);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    @SuppressWarnings("unchecked")
    static <T> TypedQuery<T> query(List<T> results) {
        var query = (TypedQuery<T>) mock(TypedQuery.class, RETURNS_SELF);
        when(query.getResultList()).thenReturn(results);
        return query;
    }

    static <T> TypedQuery<T> query(EntityManager manager, Class<T> type, List<T> results) {
        var query = query(results);
        when(manager.createQuery(anyString(), eq(type))).thenReturn(query);
        return query;
    }
}
