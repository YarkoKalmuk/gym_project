package com.epam.gym.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class GymMetrics {
    private final MeterRegistry registry;

    @Autowired
    public GymMetrics(ObjectProvider<MeterRegistry> registryProvider) {
        this(registryProvider.getIfAvailable(SimpleMeterRegistry::new));
    }

    public GymMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void authenticationSucceeded() {
        registry.counter("gym.authentication.success").increment();
    }

    public void profileRegistered(String role) {
        registry.counter("gym.profiles.registered", "role", role).increment();
    }
}
