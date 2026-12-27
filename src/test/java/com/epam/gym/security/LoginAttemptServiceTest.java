package com.epam.gym.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptServiceTest {
    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T10:00:00Z"));
    private final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    };
    private final LoginAttemptService service = new LoginAttemptService(clock);

    @Test
    void blocksAfterThreeFailuresForFiveMinutes() {
        service.loginFailed("coach");
        service.loginFailed("coach");
        assertFalse(service.isBlocked("coach"));

        service.loginFailed("coach");
        assertTrue(service.isBlocked("coach"));
        assertFalse(service.isBlocked("other"));

        now.set(now.get().plus(Duration.ofMinutes(4)));
        assertTrue(service.isBlocked("coach"));

        now.set(now.get().plus(Duration.ofMinutes(2)));
        assertFalse(service.isBlocked("coach"));
        service.loginFailed("coach");
        assertFalse(service.isBlocked("coach"));
    }

    @Test
    void successfulLoginResetsFailures() {
        service.loginFailed("coach");
        service.loginFailed("coach");
        service.loginSucceeded("coach");
        service.loginFailed("coach");

        assertFalse(service.isBlocked("coach"));
    }

    @Test
    void blacklistForgetsTokensOnlyAfterTheyExpire() {
        var blacklist = new TokenBlacklist(clock);
        blacklist.revoke("old", now.get().plusSeconds(60));
        assertTrue(blacklist.isRevoked("old"));
        assertFalse(blacklist.isRevoked("other"));

        now.set(now.get().plusSeconds(120));
        blacklist.revoke("new", now.get().plusSeconds(60));
        assertFalse(blacklist.isRevoked("old"));
        assertTrue(blacklist.isRevoked("new"));
    }
}
