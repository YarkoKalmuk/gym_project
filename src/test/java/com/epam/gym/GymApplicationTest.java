package com.epam.gym;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class GymApplicationTest {
    @Test
    void runsDemoToCompletion() {
        var output = new ByteArrayOutputStream();
        var original = System.out;
        try (var capture = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capture);
            GymApplication.main(new String[0]);
        } finally {
            System.setOut(original);
        }
        String text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Selected training: Demo workout (45 minutes)"));
        assertTrue(text.contains("Demo complete."));
        assertFalse(text.contains("password"));
    }
}
