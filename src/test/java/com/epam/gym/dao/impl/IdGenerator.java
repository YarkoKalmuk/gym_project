package com.epam.gym.dao.impl;

import java.util.Set;

final class IdGenerator {
    private long lastId;

    long nextId(Set<Long> existingIds) {
        long highestId = lastId;
        for (Long id : existingIds) {
            validateId(id);
            highestId = Math.max(highestId, id);
        }
        if (highestId == Long.MAX_VALUE) {
            throw new IllegalStateException("No more IDs available");
        }
        lastId = highestId + 1;
        return lastId;
    }

    static void validateId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("ID must be a positive number");
        }
    }
}
