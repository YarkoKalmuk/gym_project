package com.epam.gym.web;

import com.epam.gym.context.RequestTransactionContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.UUID;
import java.util.logging.Logger;

public class RequestTransactionFilter extends OncePerRequestFilter {
    public static final String HEADER_NAME = "X-Transaction-Id";
    private static final Logger LOG = Logger.getLogger(RequestTransactionFilter.class.getName());

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String transactionId = UUID.randomUUID().toString();
        RequestTransactionContext.set(transactionId);
        response.setHeader(HEADER_NAME, transactionId);
        try {
            chain.doFilter(request, response);
        } finally {
            logRequest(request, response, transactionId);
            RequestTransactionContext.clear();
        }
    }

    private static void logRequest(HttpServletRequest request, HttpServletResponse response, String transactionId) {
        Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String endpoint = route instanceof String pattern ? pattern : "unmatched";
        String message = "REST request completed method=" + request.getMethod()
                + " endpoint=" + endpoint + " status=" + response.getStatus()
                + " transactionId=" + transactionId;
        if (response.getStatus() >= 500) {
            LOG.severe(message);
        } else if (response.getStatus() >= 400) {
            LOG.warning(message);
        } else {
            LOG.info(message);
        }
    }
}
