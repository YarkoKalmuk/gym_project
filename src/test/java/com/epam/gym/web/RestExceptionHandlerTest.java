package com.epam.gym.web;

import com.epam.gym.context.RequestTransactionContext;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.core.MethodParameter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.validation.BindException;
import org.springframework.validation.BeanPropertyBindingResult;

import java.util.NoSuchElementException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class RestExceptionHandlerTest {
    private final RestExceptionHandler handler = new RestExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/items/one");

    @AfterEach
    void clearTransactionContext() {
        RequestTransactionContext.clear();
    }

    @Test
    void mapsAuthenticationValidationMissingAndConflictErrorsToSafeResponses() {
        RequestTransactionContext.set("tx-test");
        assertError(handler.authenticationFailure(new SecurityException("secret"), request),
                HttpStatus.UNAUTHORIZED, "Invalid credentials or access denied");
        assertError(handler.invalidArgument(new IllegalArgumentException("private value"), request),
                HttpStatus.BAD_REQUEST, "Invalid request");
        assertError(handler.notFound(new NoSuchElementException("private username"), request),
                HttpStatus.NOT_FOUND, "Requested resource was not found");
        assertError(handler.conflict(new IllegalStateException("private state"), request),
                HttpStatus.CONFLICT, "Request conflicts with current state");
    }

    @Test
    void mapsBindingAndProtocolErrorsToTheirExpectedStatuses() {
        var binding = new BindException(new BeanPropertyBindingResult(new Object(), "request"));
        assertError(handler.invalidRequest(binding, request), HttpStatus.BAD_REQUEST, "Invalid request");
        assertError(handler.invalidRequest(new ConstraintViolationException("invalid", Set.of()), request),
                HttpStatus.BAD_REQUEST, "Invalid request");
        assertError(handler.invalidRequest(new MissingServletRequestParameterException("name", "String"), request),
                HttpStatus.BAD_REQUEST, "Invalid request");
        assertError(handler.invalidRequest(new MethodArgumentTypeMismatchException("bad", String.class,
                "date", null, null), request), HttpStatus.BAD_REQUEST, "Invalid request");
        assertError(handler.unsupportedMediaType(new HttpMediaTypeNotSupportedException("unsupported"), request),
                HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported content type");
        assertError(handler.methodNotAllowed(new HttpRequestMethodNotSupportedException("POST"), request),
                HttpStatus.METHOD_NOT_ALLOWED, "HTTP method is not supported for this endpoint");
        assertEquals("/api/items/one", handler.invalidRequest(
                new HttpMessageNotReadableException("invalid body"), request).getBody().path());
    }

    @Test
    void mapsMissingHeadersAccordingToTheirPurpose() {
        var parameter = mock(MethodParameter.class);
        assertError(handler.missingHeader(new MissingRequestHeaderException("authorization", parameter), request),
                HttpStatus.UNAUTHORIZED, "Invalid credentials or access denied");
        assertError(handler.missingHeader(new MissingRequestHeaderException("X-Example", parameter), request),
                HttpStatus.BAD_REQUEST, "Invalid request");
    }

    @Test
    void unexpectedErrorsExposeOnlyGenericMessageAndTransactionId() {
        RequestTransactionContext.set("tx-unexpected");
        var response = handler.unexpected(new IllegalStateException("password=do-not-return"), request);
        assertError(response, HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error");
        assertEquals("tx-unexpected", response.getBody().transactionId());
        assertFalse(response.getBody().message().contains("do-not-return"));
    }

    private static void assertError(org.springframework.http.ResponseEntity<com.epam.gym.model.dto.ErrorResponse> response,
                                    HttpStatus status, String message) {
        assertEquals(status, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(status.value(), response.getBody().status());
        assertEquals(message, response.getBody().message());
    }
}
