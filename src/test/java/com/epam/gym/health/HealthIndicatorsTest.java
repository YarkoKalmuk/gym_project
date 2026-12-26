package com.epam.gym.health;

import com.epam.gym.entity.TrainingType;
import com.epam.gym.service.TrainingTypeService;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HealthIndicatorsTest {
    @Test
    void reportsDatabaseUpAndDown() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true, false);

        var indicator = new DatabaseHealthIndicator(dataSource);
        assertEquals("UP", indicator.health().getStatus().getCode());
        assertEquals("DOWN", indicator.health().getStatus().getCode());
    }

    @Test
    void reportsCatalogAvailability() {
        TrainingTypeService service = mock(TrainingTypeService.class);
        when(service.findAll()).thenReturn(List.of(new TrainingType()), List.of());

        var indicator = new TrainingCatalogHealthIndicator(service);
        assertEquals("UP", indicator.health().getStatus().getCode());
        assertEquals("DOWN", indicator.health().getStatus().getCode());
    }
}
