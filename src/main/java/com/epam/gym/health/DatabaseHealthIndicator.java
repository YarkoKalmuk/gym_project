package com.epam.gym.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

@Component
public class DatabaseHealthIndicator implements HealthIndicator {
    private final DataSource dataSource;

    public DatabaseHealthIndicator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Health health() {
        try (var connection = dataSource.getConnection()) {
            return connection.isValid(2)
                    ? Health.up().withDetail("database", "reachable").build()
                    : Health.down().withDetail("database", "unavailable").build();
        } catch (Exception exception) {
            return Health.down().withDetail("database", "unavailable").build();
        }
    }
}
