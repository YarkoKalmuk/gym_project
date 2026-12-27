package com.epam.gym.health;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.composite.CompositeMeterRegistry;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class MetricsHealthIndicator implements HealthIndicator {
    private final MeterRegistry registry;

    public MetricsHealthIndicator(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public Health health() {
        PrometheusMeterRegistry prometheus = findPrometheusRegistry();
        if (prometheus == null) {
            return Health.down().withDetail("prometheusRegistry", "missing").build();
        }
        try {
            return prometheus.scrape().isEmpty()
                    ? Health.down().withDetail("scrape", "empty").build()
                    : Health.up().withDetail("prometheusRegistry", "wired").build();
        } catch (RuntimeException exception) {
            return Health.down().withDetail("scrape", "failed").build();
        }
    }

    private PrometheusMeterRegistry findPrometheusRegistry() {
        if (registry instanceof PrometheusMeterRegistry prometheus) {
            return prometheus;
        }
        if (registry instanceof CompositeMeterRegistry composite) {
            return composite.getRegistries().stream()
                    .filter(PrometheusMeterRegistry.class::isInstance)
                    .map(PrometheusMeterRegistry.class::cast)
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }
}
