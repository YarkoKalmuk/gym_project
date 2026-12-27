package com.epam.gym.security;

import com.epam.gym.model.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {
    private static final String SECRET = "unit-test-secret-with-at-least-32-bytes!";

    @Test
    void issuesTokenThatDecodesBackToUsernameRoleAndUniqueId() {
        var service = new JwtService(SECRET, 30);

        var first = service.decode(service.issue("coach", Role.TRAINER));
        var second = service.decode(service.issue("coach", Role.TRAINER));

        assertEquals("coach", first.getSubject());
        assertEquals("TRAINER", first.getClaimAsString(JwtService.ROLE_CLAIM));
        assertEquals(java.time.Duration.ofMinutes(30), java.time.Duration.between(first.getIssuedAt(), first.getExpiresAt()));
        assertNotEquals(first.getId(), second.getId());
    }

    @Test
    void rejectsTamperedAndForeignTokens() {
        var service = new JwtService(SECRET, 30);
        String token = service.issue("coach", Role.TRAINER);

        assertThrows(JwtException.class, () -> service.decode(token.substring(0, token.length() - 2) + "xx"));
        assertThrows(JwtException.class, () -> new JwtService("another-secret-with-at-least-32-bytes!!", 30)
                .decode(token));
        assertThrows(JwtException.class, () -> service.decode("not-a-token"));
    }

    @Test
    void generatesRandomKeyWhenSecretIsBlank() {
        var first = new JwtService("", 30);
        var second = new JwtService(null, 30);

        assertEquals("coach", first.decode(first.issue("coach", Role.TRAINEE)).getSubject());
        assertThrows(JwtException.class, () -> second.decode(first.issue("coach", Role.TRAINEE)));
    }
}
