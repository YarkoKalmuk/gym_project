package com.epam.gym.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginAttemptService {
    static final int MAX_FAILURES = 3;
    static final Duration BLOCK_DURATION = Duration.ofMinutes(5);

    private record Attempts(int failures, Instant blockedUntil) {
    }

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public boolean isBlocked(String username) {
        Instant now = clock.instant();
        Attempts current = attempts.get(username);
        if (current == null || current.blockedUntil() == null) {
            return false;
        }
        if (current.blockedUntil().isAfter(now)) {
            return true;
        }
        attempts.remove(username, current);
        return false;
    }

    public void loginFailed(String username) {
        Instant now = clock.instant();
        attempts.merge(username, new Attempts(1, null), (old, ignored) -> {
            if (old.blockedUntil() != null && !old.blockedUntil().isAfter(now)) {
                return new Attempts(1, null);
            }
            int failures = old.failures() + 1;
            return new Attempts(failures, failures >= MAX_FAILURES ? now.plus(BLOCK_DURATION) : null);
        });
    }

    public void loginSucceeded(String username) {
        attempts.remove(username);
    }
}
