package com.wil.kpi_backend.auth;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Small in-memory sliding-window limiter. Counters reset when the application restarts,
 * which is acceptable for a single-instance deployment.
 */
@Component
public class PasswordResetRateLimiter {

    private static final int PRUNE_THRESHOLD = 10_000;

    private final Map<String, ConcurrentLinkedDeque<Instant>> attempts = new ConcurrentHashMap<>();

    public boolean tryAcquire(String key, int max, Duration window) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(window);
        boolean[] allowed = {false};

        attempts.compute(key, (k, existing) -> {
            ConcurrentLinkedDeque<Instant> deque = existing == null ? new ConcurrentLinkedDeque<>() : existing;
            while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
                deque.pollFirst();
            }
            if (deque.size() < max) {
                deque.addLast(now);
                allowed[0] = true;
            }
            return deque;
        });

        if (attempts.size() > PRUNE_THRESHOLD) {
            attempts.entrySet().removeIf(entry -> {
                Instant last = entry.getValue().peekLast();
                return last == null || last.isBefore(cutoff);
            });
        }
        return allowed[0];
    }
}
