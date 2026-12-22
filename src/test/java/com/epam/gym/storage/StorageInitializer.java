package com.epam.gym.storage;

import com.epam.gym.entity.*;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.io.DefaultResourceLoader;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public class StorageInitializer implements BeanPostProcessor {
    private static final Logger LOG = Logger.getLogger(StorageInitializer.class.getName());
    private static final List<String> HEADER = List.of("entity", "id", "firstName", "lastName",
            "username", "password", "active", "dateOfBirth", "address", "specialization",
            "traineeId", "trainerId", "name", "type", "date", "durationMinutes");
    private final Map<Long, Trainee> trainees = new HashMap<>();
    private final Map<Long, Trainer> trainers = new HashMap<>();
    private final Map<Long, Training> trainings = new HashMap<>();
    private final Map<String, Map<Long, ?>> data = Map.of(
            "traineeStorage", trainees, "trainerStorage", trainers, "trainingStorage", trainings);

    public StorageInitializer(String path) {
        var resource = new DefaultResourceLoader().getResource(path);
        int recordNumber = 1;
        try (var csv = new CsvReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            if (!HEADER.equals(csv.readRecord())) throw new IllegalArgumentException("Unexpected CSV header");
            List<String> fields;
            while ((fields = csv.readRecord()) != null) {
                recordNumber++;
                if (fields.size() == 1 && fields.getFirst().isBlank()) continue;
                if (fields.size() != HEADER.size()) throw new IllegalArgumentException("Wrong number of columns");
                long id = Long.parseLong(fields.get(1));
                if (id <= 0) throw new IllegalArgumentException("ID must be positive");
                switch (fields.getFirst()) {
                    case "trainee" -> {
                        var trainee = new Trainee();
                        trainee.setUserId(id);
                        user(trainee, fields);
                        trainee.setDateOfBirth(fields.get(7).isEmpty() ? null : LocalDate.parse(fields.get(7)));
                        trainee.setAddress(fields.get(8));
                        put(trainees, id, trainee);
                    }
                    case "trainer" -> {
                        var trainer = new Trainer();
                        trainer.setUserId(id);
                        user(trainer, fields);
                        trainer.setSpecialization(type(fields.get(9)));
                        put(trainers, id, trainer);
                    }
                    case "training" -> {
                        var training = new Training();
                        training.setId(id);
                        training.setTraineeId(Long.valueOf(fields.get(10)));
                        training.setTrainerId(Long.valueOf(fields.get(11)));
                        training.setName(fields.get(12));
                        training.setType(type(fields.get(13)));
                        training.setDate(LocalDate.parse(fields.get(14)));
                        training.setDurationMinutes(Integer.parseInt(fields.get(15)));
                        put(trainings, id, training);
                    }
                    default -> throw new IllegalArgumentException("Unknown entity type");
                }
            }
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Cannot read seed CSV: " + path + " near record " + recordNumber);
        } catch (RuntimeException exception) {
            String reason = exception.getClass() == IllegalArgumentException.class
                    ? exception.getMessage() : "Invalid number or date";
            throw new IllegalStateException("Invalid seed CSV: " + path + " at record " + recordNumber + ": " + reason);
        }

        for (var training : trainings.values()) {
            if (!trainees.containsKey(training.getTraineeId()) || !trainers.containsKey(training.getTrainerId())) {
                throw new IllegalStateException("Unknown participant in seed CSV: " + path
                        + " for training ID " + training.getId());
            }
        }
        LOG.info("Seed data loaded: trainees=" + trainees.size()
                + ", trainers=" + trainers.size() + ", trainings=" + trainings.size());
    }

    private static <T> void put(Map<Long, T> map, long id, T entity) {
        if (map.putIfAbsent(id, entity) != null) throw new IllegalArgumentException("Duplicate ID");
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        var records = data.get(beanName);
        if (records != null) ((Map<Long, Object>) bean).putAll(records);
        return bean;
    }

    private static void user(User user, List<String> fields) {
        user.setFirstName(fields.get(2));
        user.setLastName(fields.get(3));
        user.setUsername(fields.get(4));
        user.setPassword(fields.get(5));
        if (!fields.get(6).equals("true") && !fields.get(6).equals("false")) {
            throw new IllegalArgumentException("Active must be true or false");
        }
        user.setActive(Boolean.parseBoolean(fields.get(6)));
    }

    private static TrainingType type(String name) {
        var type = new TrainingType();
        type.setName(name);
        return type;
    }
}
