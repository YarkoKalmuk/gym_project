package com.epam.gym.health;

import io.micrometer.core.instrument.composite.CompositeMeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MetricsHealthIndicatorTest {
    @Test
    void isUpWhenPrometheusRegistryIsWired() {
        var prometheus = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        prometheus.counter("probe").increment();

        assertEquals("UP", new MetricsHealthIndicator(prometheus).health().getStatus().getCode());
    }

    @Test
    void isUpWhenPrometheusRegistryIsInsideComposite() {
        var composite = new CompositeMeterRegistry();
        var prometheus = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        composite.add(prometheus);
        prometheus.counter("probe").increment();

        assertEquals("UP", new MetricsHealthIndicator(composite).health().getStatus().getCode());
    }

    @Test
    void isDownWithoutPrometheusRegistry() {
        assertEquals("DOWN", new MetricsHealthIndicator(new SimpleMeterRegistry()).health().getStatus().getCode());
        assertEquals("DOWN", new MetricsHealthIndicator(new CompositeMeterRegistry()).health().getStatus().getCode());
    }

    @Test
    void isDownWhenScrapeIsEmptyOrFails() {
        var empty = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        empty.config().meterFilter(io.micrometer.core.instrument.config.MeterFilter.deny());
        assertEquals("DOWN", new MetricsHealthIndicator(empty).health().getStatus().getCode());

        var failing = mock(PrometheusMeterRegistry.class);
        when(failing.scrape()).thenThrow(new IllegalStateException("boom"));
        assertEquals("DOWN", new MetricsHealthIndicator(failing).health().getStatus().getCode());
    }
}
