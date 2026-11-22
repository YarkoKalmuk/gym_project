package com.epam.gym;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class GymApplicationTest {
    @Test
    void startsAndClosesSpringContext() {
        assertDoesNotThrow(() -> GymApplication.main(new String[0]));
    }
}
