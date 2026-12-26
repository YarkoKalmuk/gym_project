package com.epam.gym.metrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GymMetricsTest {
    @Test
    void recordsAuthenticationAndRegistrationCounters() {
        var registry = new SimpleMeterRegistry();
        var metrics = new GymMetrics(registry);

        metrics.authenticationSucceeded();
        metrics.profileRegistered("trainee");
        metrics.profileRegistered("trainer");

        assertEquals(1.0, registry.get("gym.authentication.success").counter().count());
        assertEquals(1.0, registry.get("gym.profiles.registered").tag("role", "trainee").counter().count());
        assertEquals(1.0, registry.get("gym.profiles.registered").tag("role", "trainer").counter().count());
    }
}
