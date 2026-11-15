package com.epam.gym.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvReaderTest {
    @ParameterizedTest
    @ValueSource(strings = {"a,b,", "a,b,\n", "a,b,\r", "a,b,\r\n"})
    void preservesTrailingEmptyFieldsWithDifferentLineEndings(String input) throws Exception {
        try (var csv = new CsvReader(new StringReader(input))) {
            assertEquals(List.of("a", "b", ""), csv.readRecord());
            assertNull(csv.readRecord());
        }
    }

    @Test
    void handlesQuotedFieldsAndFinalRecordWithoutNewline() throws Exception {
        try (var csv = new CsvReader(new StringReader("\"a,b\",\"a\"\"b\",\"line\nnext\"\rfinal,\"\""))) {
            assertEquals(List.of("a,b", "a\"b", "line\nnext"), csv.readRecord());
            assertEquals(List.of("final", ""), csv.readRecord());
            assertNull(csv.readRecord());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"a\"b,c", "\"a\"b,c", "\"unfinished"})
    void rejectsInvalidQuoting(String input) throws Exception {
        try (var csv = new CsvReader(new StringReader(input))) {
            assertThrows(IOException.class, csv::readRecord);
        }
    }
}
