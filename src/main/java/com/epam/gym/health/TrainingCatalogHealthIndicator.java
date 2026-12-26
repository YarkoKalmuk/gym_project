package com.epam.gym.health;

import com.epam.gym.service.TrainingTypeService;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class TrainingCatalogHealthIndicator implements HealthIndicator {
    private final TrainingTypeService trainingTypes;

    public TrainingCatalogHealthIndicator(TrainingTypeService trainingTypes) {
        this.trainingTypes = trainingTypes;
    }

    @Override
    public Health health() {
        try {
            int count = trainingTypes.findAll().size();
            return count > 0
                    ? Health.up().withDetail("trainingTypes", count).build()
                    : Health.down().withDetail("trainingTypes", 0).build();
        } catch (RuntimeException exception) {
            return Health.down().withDetail("trainingTypes", "unavailable").build();
        }
    }
}
