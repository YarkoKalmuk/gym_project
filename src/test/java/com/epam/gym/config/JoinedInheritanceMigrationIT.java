package com.epam.gym.config;

import com.epam.gym.entity.Trainee;
import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Credentials;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

import java.util.Map;
import java.util.UUID;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class JoinedInheritanceMigrationIT {
    @Test
    void migratesExistingProfilesAssignmentsAndTrainingWithoutLosingCredentials() {
        String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        var dataSource = new DriverManagerDataSource(url, "sa", "");
        var jdbc = new JdbcTemplate(dataSource);
        new ResourceDatabasePopulator(new ClassPathResource("db/legacy_schema.sql")).execute(dataSource);
        String hash = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode("secret");
        jdbc.update("insert into users(id, first_name, last_name, username, password_hash, active) "
                + "values (10, 'Jane', 'Smith', 'Jane.Smith', ?, true), "
                + "(20, 'John', 'Jones', 'John.Jones', ?, true)", hash, hash);
        jdbc.update("insert into training_type(id, name) values (8, 'yoga')");
        jdbc.update("insert into trainee(id, user_id, address) values (1, 10, 'Address')");
        jdbc.update("insert into trainer(id, user_id, specialization_id) values (2, 20, 8)");
        jdbc.update("insert into trainee_trainer(id, trainee_id, trainer_id) values (3, 1, 2)");
        jdbc.update("insert into training(id, trainee_id, trainer_id, type_id, name, training_date, duration_minutes) "
                + "values (4, 1, 2, 8, 'Yoga', DATE '2026-01-15', 30)");

        assertThrows(Exception.class, () -> openContext(url));
        new ResourceDatabasePopulator(new ClassPathResource("db/migrate_to_joined_inheritance.sql"))
                .execute(dataSource);

        try (var context = openContext(url)) {
            var gym = context.getBean(GymFacade.class);
            var credentials = new Credentials("Jane.Smith", "secret");
            assertTrue(gym.matchesTrainee(credentials));
            assertEquals(10L, gym.findTraineeByUsername(credentials).profile().getUserId());
            assertEquals(20L, gym.findTraineeByUsername(credentials).assignments().getFirst().getUserId());
            assertEquals(1, gym.findTraineeTrainings(credentials, null, null, null, null).size());
            var newTrainee = new Trainee();
            newTrainee.setFirstName("New");
            newTrainee.setLastName("Person");
            var created = gym.createTrainee(newTrainee);
            assertTrue(created.getUserId() > 20);
            assertEquals(10L, jdbc.queryForObject("select trainee_id from training where id = 4", Long.class));
            assertEquals(20L, jdbc.queryForObject("select trainer_id from training where id = 4", Long.class));
            assertEquals(1, jdbc.update("insert into trainee_trainer(trainee_id, trainer_id) "
                    + "values (?, ?)", created.getUserId(), 20));
            assertTrue(jdbc.queryForObject("select max(id) from trainee_trainer", Long.class) > 3);
            assertTrue(gym.addTraining(credentials, "Jane.Smith", "John.Jones", "New training",
                    LocalDate.of(2026, 2, 1), "yoga", 30).getId() > 4);
            for (int i = 0; i < 26; i++) {
                var extra = new Trainee();
                extra.setFirstName("Extra" + i);
                extra.setLastName("Person");
                assertTrue(gym.createTrainee(extra).getUserId() > 20);
            }
        }
        try (var context = openContext(url)) {
            var extra = new Trainee();
            extra.setFirstName("After");
            extra.setLastName("Restart");
            assertTrue(context.getBean(GymFacade.class).createTrainee(extra).getUserId() > 20);
        }
    }

    @Test
    void refusesToMigrateAnAccountWithBothRolesOrNoProfile() {
        String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        var dataSource = new DriverManagerDataSource(url, "sa", "");
        var jdbc = new JdbcTemplate(dataSource);
        new ResourceDatabasePopulator(new ClassPathResource("db/legacy_schema.sql")).execute(dataSource);
        jdbc.update("insert into users(id, first_name, last_name, username, password_hash, active) "
                + "values (1, 'A', 'B', 'a', 'hash', true), (2, 'C', 'D', 'b', 'hash', true)");
        jdbc.update("insert into training_type(id, name) values (1, 'yoga')");
        jdbc.update("insert into trainee(id, user_id) values (1, 1)");
        jdbc.update("insert into trainer(id, user_id, specialization_id) values (1, 1, 1)");
        var migration = new ResourceDatabasePopulator(
                new ClassPathResource("db/migrate_to_joined_inheritance.sql"));

        assertThrows(DataAccessException.class, () -> migration.execute(dataSource));
        jdbc.update("delete from trainer");
        assertThrows(DataAccessException.class, () -> migration.execute(dataSource));
        assertEquals(2, jdbc.queryForObject("select count(*) from users", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from trainee where user_id = 1", Integer.class));
    }

    private static AnnotationConfigApplicationContext openContext(String url) {
        var context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("migrationTest", Map.of("gym.db.url", url)));
        context.register(AppConfig.class);
        try {
            context.refresh();
            return context;
        } catch (RuntimeException failure) {
            context.close();
            throw failure;
        }
    }
}
