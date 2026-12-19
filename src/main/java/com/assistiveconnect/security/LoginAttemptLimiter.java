package com.assistiveconnect.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Counts wrong passwords per email and blocks further attempts for a while. */
@Component
public class LoginAttemptLimiter {

    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    // email -> times of recent wrong passwords, oldest first
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    /** How many seconds the caller must wait, or 0 if another attempt is allowed. */
    public long secondsUntilAllowed(String email) {
        return secondsUntilAllowed(email, Instant.now());
    }

    long secondsUntilAllowed(String email, Instant now) {
        Deque<Instant> recent = failures.get(normalize(email));
        if (recent == null) {
            return 0;
        }
        synchronized (recent) {
            prune(recent, now);
            if (recent.size() < MAX_FAILURES) {
                return 0;
            }
            // The block ends when the oldest of the recent failures ages out
            Instant unblocked = recent.peekFirst().plus(WINDOW);
            return Math.max(1, Duration.between(now, unblocked).getSeconds());
        }
    }

    public void recordFailure(String email) {
        recordFailure(email, Instant.now());
    }

    void recordFailure(String email, Instant now) {
        Deque<Instant> recent = failures.computeIfAbsent(normalize(email), k -> new ArrayDeque<>());
        synchronized (recent) {
            prune(recent, now);
            recent.addLast(now);
        }
    }

    public void clear(String email) {
        failures.remove(normalize(email));
    }

    // Stops the map growing forever when someone tries many different emails
    @Scheduled(fixedDelay = 900_000)
    public void evictStale() {
        Instant now = Instant.now();
        failures.entrySet().removeIf(entry -> {
            synchronized (entry.getValue()) {
                prune(entry.getValue(), now);
                return entry.getValue().isEmpty();
            }
        });
    }

    private void prune(Deque<Instant> recent, Instant now) {
        Instant cutoff = now.minus(WINDOW);
        while (!recent.isEmpty() && recent.peekFirst().isBefore(cutoff)) {
            recent.pollFirst();
        }
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}