package com.epam.gym.config;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseLoggingTest {
    @Test
    void keepsSqlStateAndRejectsRawDiagnosticsAndExceptions() {
        var logger = Logger.getLogger("org.hibernate.engine.jdbc.spi.SqlExceptionHelper");
        var previous = logger.getFilter();
        try {
            DatabaseLogging.restrictJdbcDiagnostics();
            var filter = logger.getFilter();
            var status = new LogRecord(Level.WARNING, "SQL Error: 23505, SQLState: 23505");
            assertTrue(filter.isLoggable(status));
            assertFalse(filter.isLoggable(new LogRecord(Level.SEVERE,
                    "Unique index violation for username Personal.Name")));
            status.setThrown(new SQLException("Sensitive values"));
            assertFalse(filter.isLoggable(status));
        } finally {
            logger.setFilter(previous);
        }
    }
}
