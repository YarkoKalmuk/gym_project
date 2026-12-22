package com.epam.gym.storage;

import com.epam.gym.entity.Trainee;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StorageInitializerTest {
    @TempDir
    Path directory;

    private String file(String name, String content) throws Exception {
        Path path = directory.resolve(name);
        Files.writeString(path, content);
        return path.toUri().toString();
    }

    private static final String HEADER = "entity,id,firstName,lastName,username,password,active,dateOfBirth,address,specialization,traineeId,trainerId,name,type,date,durationMinutes\n";

    private StorageInitializer loader(String rows) throws Exception {
        return new StorageInitializer(file("gym.csv", HEADER + rows));
    }

    @Test
    void reportsMissingFile() {
        var exception = assertThrows(IllegalStateException.class,
                () -> new StorageInitializer("classpath:not-present.csv"));
        assertTrue(exception.getMessage().contains("Cannot read seed CSV"));
    }

    @Test
    void reportsMalformedRowsWithoutExposingPasswords() {
        var exception = assertThrows(IllegalStateException.class,
                () -> loader("trainee,1,First,Last,user,secret,maybe,,address,,,,,,,\n"));
        assertTrue(exception.getMessage().contains("record 2"));
        assertFalse(exception.getMessage().contains("secret"));
    }

    @Test
    void rejectsDuplicateIds() {
        String row = "trainee,1,First,Last,user,password,true,,address,,,,,,,\n";
        assertThrows(IllegalStateException.class, () -> loader(row + row));
    }

    @Test
    void rejectsUnknownTrainingReferences() {
        assertThrows(IllegalStateException.class,
                () -> loader("training,1,,,,,,,,,99,99,Workout,Fitness,2026-11-16,60\n"));
    }

    @Test
    void supportsHeaderOnlyFilesAndBlankLines() throws Exception {
        var initializer = loader("\n");
        var map = new java.util.HashMap<Long, Trainee>();
        assertSame(map, initializer.postProcessBeforeInitialization(map, "traineeStorage"));
        assertTrue(map.isEmpty());
        Object unrelated = new Object();
        assertSame(unrelated, initializer.postProcessBeforeInitialization(unrelated, "unrelated"));
    }

    @Test
    void supportsQuotedCommasEscapedQuotesAndMultilineFields() throws Exception {
        var initializer = loader("trainee,1,First,Last,user,password,true,,\"12 Oak, \"\"Kyiv\"\"\nApartment 2\",,,,,,,\n");
        var map = new java.util.HashMap<Long, Trainee>();
        initializer.postProcessBeforeInitialization(map, "traineeStorage");
        assertEquals("12 Oak, \"Kyiv\"\nApartment 2", map.get(1L).getAddress());
    }

    @Test
    void acceptsTrainingBeforeParticipants() throws Exception {
        loader("training,1,,,,,,,,,1,1,Workout,Fitness,2026-11-16,60\n"
                + "trainer,1,Alex,Green,Alex.Green,password,true,,,Fitness,,,,,,\n"
                + "trainee,1,Emma,Brown,Emma.Brown,password,true,,address,,,,,,,\n");
    }

    @Test
    void rejectsMalformedQuotingUnknownEntityAndBadHeader() throws Exception {
        assertThrows(IllegalStateException.class, () -> loader("trainee,1,\"unclosed"));
        assertThrows(IllegalStateException.class,
                () -> loader("other,1,,,,,,,,,,,,,,\n"));
        String path = file("bad.csv", "wrong,header\n");
        assertThrows(IllegalStateException.class, () -> new StorageInitializer(path));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "trainee,1,First",
            "trainee,0,First,Last,user,password,true,,address,,,,,,,",
            "trainee,abc,First,Last,user,password,true,,address,,,,,,,",
            "trainee,1,First,Last,user,password,true,invalid,address,,,,,,,"
    })
    void rejectsMalformedColumnsIdsAndDates(String row) {
        assertThrows(IllegalStateException.class, () -> loader(row));
    }

    @Test
    void supportsInactiveProfilesAndRejectsMissingTrainer() throws Exception {
        var initializer = loader("trainee,1,First,Last,user,password,false,,address,,,,,,,\n");
        var map = new java.util.HashMap<Long, Trainee>();
        initializer.postProcessBeforeInitialization(map, "traineeStorage");
        assertFalse(map.get(1L).isActive());
        assertThrows(IllegalStateException.class, () -> loader(
                "trainee,1,First,Last,user,password,false,,address,,,,,,,\n"
                + "training,1,,,,,,,,,1,99,Workout,Fitness,2026-11-16,60\n"));
    }
}
