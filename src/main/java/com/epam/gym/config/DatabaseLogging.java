package com.epam.gym.config;

import java.util.logging.Logger;
import java.util.regex.Pattern;

final class DatabaseLogging {
    private static final Logger JDBC_ERRORS = Logger.getLogger("org.hibernate.engine.jdbc.spi.SqlExceptionHelper");
    private static final Pattern SQL_STATE_MESSAGE = Pattern.compile("SQL Error: -?\\d+, SQLState: [A-Za-z0-9]{5}");

    private DatabaseLogging() {
    }

    static void restrictJdbcDiagnostics() {
        // Hibernate emits the SQL state separately from the driver's potentially sensitive diagnostic.
        JDBC_ERRORS.setFilter(record -> record.getThrown() == null && record.getMessage() != null
                && SQL_STATE_MESSAGE.matcher(record.getMessage()).matches());
    }
}
