package com.epam.gym.dao.impl;

import com.epam.gym.entity.Trainee;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryTraineeDaoTest {
    @Test
    void creationRespectsSeedDataIncludingDataLoadedAfterDaoConstruction() {
        var storage = new HashMap<Long, Trainee>();
        var dao = new InMemoryTraineeDao(storage);
        var seeded = new Trainee();
        seeded.setUserId(40L);
        storage.put(40L, seeded);
        var created = dao.create(new Trainee());
        assertEquals(41L, created.getUserId());
        assertSame(seeded, dao.findById(40L).orElseThrow());
        assertSame(created, storage.get(41L));
        storage.put(100L, new Trainee());
        assertEquals(101L, dao.create(new Trainee()).getUserId());
    }

    @Test
    void lookupAndListingHandleMissingRecordsAndProtectCollectionStructure() {
        var dao = new InMemoryTraineeDao(new HashMap<>());
        assertTrue(dao.findById(1L).isEmpty());
        var first = dao.create(new Trainee());
        var snapshot = dao.findAll();
        dao.create(new Trainee());
        assertEquals(1, snapshot.size());
        assertSame(first, snapshot.getFirst());
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        assertEquals(2, dao.findAll().size());
    }

    @Test
    void rejectsInvalidInputAndCallerSuppliedIds() {
        var dao = new InMemoryTraineeDao(new HashMap<>());
        assertThrows(IllegalArgumentException.class, () -> dao.create(null));
        var supplied = new Trainee();
        supplied.setUserId(1L);
        assertThrows(IllegalArgumentException.class, () -> dao.create(supplied));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(null));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(0L));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(-1L));
        assertTrue(dao.findAll().isEmpty());
    }

    @Test
    void refusesToOverflowIdsOrOverwriteSeededRecords() {
        var storage = new HashMap<Long, Trainee>();
        var seeded = new Trainee();
        seeded.setUserId(Long.MAX_VALUE);
        storage.put(Long.MAX_VALUE, seeded);
        var dao = new InMemoryTraineeDao(storage);
        var entity = new Trainee();
        assertThrows(IllegalStateException.class, () -> dao.create(entity));
        assertNull(entity.getUserId());
        assertSame(seeded, storage.get(Long.MAX_VALUE));
    }

    @Test
    void updatesExistingRecordsAndRejectsMissingOnes() {
        var dao = new InMemoryTraineeDao(new HashMap<>());
        var created = dao.create(new Trainee());
        var replacement = new Trainee();
        replacement.setUserId(created.getUserId());
        replacement.setFirstName("Updated");
        assertSame(replacement, dao.update(replacement));
        assertEquals("Updated", dao.findById(created.getUserId()).orElseThrow().getFirstName());
        replacement.setUserId(999L);
        assertThrows(NoSuchElementException.class, () -> dao.update(replacement));
        assertThrows(IllegalArgumentException.class, () -> dao.update(null));
        assertThrows(IllegalArgumentException.class, () -> dao.update(new Trainee()));
        assertEquals(1, dao.findAll().size());
    }

    @Test
    void deletionDoesNotReuseIdsAndRejectsMissingRecords() {
        var dao = new InMemoryTraineeDao(new HashMap<>());
        var first = dao.create(new Trainee());
        dao.deleteById(first.getUserId());
        assertTrue(dao.findById(first.getUserId()).isEmpty());
        assertThrows(NoSuchElementException.class, () -> dao.deleteById(first.getUserId()));
        assertThrows(IllegalArgumentException.class, () -> dao.deleteById(null));
        assertThrows(IllegalArgumentException.class, () -> dao.deleteById(0L));
        assertEquals(2L, dao.create(new Trainee()).getUserId());
    }
}
