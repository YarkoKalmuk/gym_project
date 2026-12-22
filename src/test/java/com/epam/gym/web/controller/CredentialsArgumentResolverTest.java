package com.epam.gym.web.controller;

import com.epam.gym.model.Credentials;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.context.request.ServletWebRequest;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CredentialsArgumentResolverTest {
    private final CredentialsArgumentResolver resolver = new CredentialsArgumentResolver();

    @Test
    void supportsOnlyAnnotatedCredentialParameters() throws Exception {
        var method = getClass().getDeclaredMethod("parameters", Credentials.class, Credentials.class, String.class);
        assertTrue(resolver.supportsParameter(new MethodParameter(method, 0)));
        assertFalse(resolver.supportsParameter(new MethodParameter(method, 1)));
        assertFalse(resolver.supportsParameter(new MethodParameter(method, 2)));
    }

    @Test
    void resolvesBasicCredentialsAndRejectsMissingOrMalformedHeaders() throws Exception {
        var method = getClass().getDeclaredMethod("parameters", Credentials.class, Credentials.class, String.class);
        var parameter = new MethodParameter(method, 0);
        var request = new MockHttpServletRequest();
        var webRequest = new ServletWebRequest(request);
        var missing = assertThrows(MissingRequestHeaderException.class,
                () -> resolver.resolveArgument(parameter, null, webRequest, null));
        assertEquals("Authorization", missing.getHeaderName());

        request.addHeader("Authorization", "Basic " + Base64.getEncoder()
                .encodeToString("user:pass:word".getBytes(StandardCharsets.UTF_8)));
        assertEquals(new Credentials("user", "pass:word"), resolver.resolveArgument(parameter, null, webRequest, null));

        var invalid = new MockHttpServletRequest();
        invalid.addHeader("Authorization", "Basic invalid!");
        assertThrows(SecurityException.class,
                () -> resolver.resolveArgument(parameter, null, new ServletWebRequest(invalid), null));
    }

    @Test
    void rejectsDecodedCredentialsWithMissingUsernamePasswordOrSeparator() {
        for (String value : List.of("", "username", ":password", "username:")) {
            String header = "Basic " + Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
            assertThrows(SecurityException.class, () -> RestCredentials.fromAuthorization(header));
        }
    }

    private void parameters(@CurrentCredentials Credentials annotated, Credentials plain,
                            @CurrentCredentials String wrongType) {
    }
}
