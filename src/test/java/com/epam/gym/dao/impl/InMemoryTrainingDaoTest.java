package com.epam.gym.dao.impl;

import com.epam.gym.entity.Training;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryTrainingDaoTest {
    @Test
    void creationRespectsSeedDataIncludingDataLoadedAfterDaoConstruction() {
        var storage = new HashMap<Long, Training>();
        var dao = new InMemoryTrainingDao(storage);
        var seeded = new Training();
        seeded.setId(40L);
        storage.put(40L, seeded);
        var created = dao.create(new Training());
        assertEquals(41L, created.getId());
        assertSame(seeded, dao.findById(40L).orElseThrow());
        assertSame(created, storage.get(41L));
        storage.put(100L, new Training());
        assertEquals(101L, dao.create(new Training()).getId());
    }

    @Test
    void lookupAndListingHandleMissingRecordsAndProtectCollectionStructure() {
        var dao = new InMemoryTrainingDao(new HashMap<>());
        assertTrue(dao.findById(1L).isEmpty());
        var first = dao.create(new Training());
        var snapshot = dao.findAll();
        dao.create(new Training());
        assertEquals(1, snapshot.size());
        assertSame(first, snapshot.getFirst());
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        assertEquals(2, dao.findAll().size());
    }

    @Test
    void rejectsInvalidInputAndCallerSuppliedIds() {
        var dao = new InMemoryTrainingDao(new HashMap<>());
        assertThrows(IllegalArgumentException.class, () -> dao.create(null));
        var supplied = new Training();
        supplied.setId(1L);
        assertThrows(IllegalArgumentException.class, () -> dao.create(supplied));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(null));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(0L));
        assertThrows(IllegalArgumentException.class, () -> dao.findById(-1L));
        assertTrue(dao.findAll().isEmpty());
    }

    @Test
    void refusesToOverflowIdsOrOverwriteSeededRecords() {
        var storage = new HashMap<Long, Training>();
        var seeded = new Training();
        seeded.setId(Long.MAX_VALUE);
        storage.put(Long.MAX_VALUE, seeded);
        var dao = new InMemoryTrainingDao(storage);
        var entity = new Training();
        assertThrows(IllegalStateException.class, () -> dao.create(entity));
        assertNull(entity.getId());
        assertSame(seeded, storage.get(Long.MAX_VALUE));
    }
}
