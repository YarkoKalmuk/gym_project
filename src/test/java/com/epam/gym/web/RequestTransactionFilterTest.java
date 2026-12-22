package com.epam.gym.web;

import com.epam.gym.context.RequestTransactionContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.ArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class RequestTransactionFilterTest {
    private final ExposedFilter filter = new ExposedFilter();

    @AfterEach
    void clearTransactionContext() {
        RequestTransactionContext.clear();
    }

    @Test
    void createsResponseCorrelationIdAndClearsRequestContextAfterServerError() throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/trainees");
        request.setRequestURI("/api/trainees/Avery.Secret");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/trainees");
        var response = new MockHttpServletResponse();
        FilterChain chain = (servletRequest, servletResponse) ->
                ((HttpServletResponse) servletResponse).setStatus(500);
        var messages = new ArrayList<String>();
        Handler logCapture = new Handler() {
            @Override
            public void publish(LogRecord record) {
                messages.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(RequestTransactionFilter.class.getName());
        logger.addHandler(logCapture);
        try {
            filter.apply(request, response, chain);

            String transactionId = response.getHeader(RequestTransactionFilter.HEADER_NAME);
            assertNotNull(transactionId);
            assertEquals(transactionId, java.util.UUID.fromString(transactionId).toString());
            assertEquals(500, response.getStatus());
            assertNull(RequestTransactionContext.get());
            assertTrue(messages.getFirst().contains("endpoint=/api/trainees"));
            assertFalse(messages.getFirst().contains("Avery.Secret"));
            assertTrue(messages.getFirst().contains(transactionId));
        } finally {
            logger.removeHandler(logCapture);
        }
    }

    private static final class ExposedFilter extends RequestTransactionFilter {
        void apply(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            doFilterInternal(request, response, chain);
        }
    }
}
