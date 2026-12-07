package com.epam.gym.dao.impl;

import com.epam.gym.entity.Trainer;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryTrainerDaoTest {
    @Test
    void creationRespectsSeedDataIncludingDataLoadedAfterDaoConstruction() {
        var storage = new HashMap<Long, Trainer>();
        var dao = new InMemoryTrainerDao(storage);
        var seeded = new Trainer();
        seeded.setUserId(40L);
        storage.put(40L, seeded);
        var created = dao.create(new Trainer());
        assertEquals(41L, created.getUserId());
        assertSame(seeded, dao.findById(40L).orElseThrow());
        assertSame(created, storage.get(41L));
        storage.put(100L, new Trainer());
        assertEquals(101L, dao.create(new Trainer()).getUserId());
    }

    @Test
    void lookupAndListingHandleMissingRecordsAndProtectCollectionStructure() {
        var dao = new InMemoryTrainerDao(new HashMap<>());
        assertTrue(dao.findById(1L).isEmpty());
        var first = dao.create(new Trainer());
        var snapshot = dao.findAll();
        dao.create(new Trainer());
        assertEquals(1, snapshot.size());
        assertSame(first, snapshot.getFirst());
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        assertEquals(2, dao.findAll().size());
    }

    @Test
    void rejectsInvalidInputAndCallerSuppliedIds() {
        var dao = new InMemoryTrainerDao(new HashMap<>());
        assertThrows(IllegalArgumentException.class, () -> dao.create(null));
        var supplied = new Trainer();
        supplied.setUserId(1L);
        assertThrows(IllegalArgumentException.class, () -> dao.create(supplied));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(null));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(0L));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(-1L));
        assertTrue(dao.findAll().isEmpty());
    }

    @Test
    void refusesToOverflowIdsOrOverwriteSeededRecords() {
        var storage = new HashMap<Long, Trainer>();
        var seeded = new Trainer();
        seeded.setUserId(Long.MAX_VALUE);
        storage.put(Long.MAX_VALUE, seeded);
        var dao = new InMemoryTrainerDao(storage);
        var entity = new Trainer();
        assertThrows(IllegalStateException.class, () -> dao.create(entity));
        assertNull(entity.getUserId());
        assertSame(seeded, storage.get(Long.MAX_VALUE));
    }

    @Test
    void updatesExistingRecordsAndRejectsMissingOnes() {
        var dao = new InMemoryTrainerDao(new HashMap<>());
        var created = dao.create(new Trainer());
        var replacement = new Trainer();
        replacement.setUserId(created.getUserId());
        replacement.setFirstName("Updated");
        assertSame(replacement, dao.update(replacement));
        assertEquals("Updated", dao.findById(created.getUserId()).orElseThrow().getFirstName());
        replacement.setUserId(999L);
        assertThrows(NoSuchElementException.class, () -> dao.update(replacement));
        assertThrows(IllegalArgumentException.class, () -> dao.update(null));
        assertThrows(IllegalArgumentException.class, () -> dao.update(new Trainer()));
        assertEquals(1, dao.findAll().size());
    }
}
