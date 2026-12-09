package com.sitespend.common;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Sliding-window limiter for abuse-prone public endpoints (login, sign-up, invites).
 * In-memory per task; with at most two API tasks the effective limit is at most double.
 */
@Component
public class RateLimiter {

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Records a hit for the key and throws 429 once more than max hits fall inside the window. */
    public void check(String key, int max, Duration window) {
        long now = clock.millis();
        long cutoff = now - window.toMillis();
        Deque<Long> times = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst() < cutoff) {
                times.pollFirst();
            }
            if (times.size() >= max) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many attempts. Please wait a few minutes and try again.");
            }
            times.addLast(now);
        }
        if (hits.size() > 50_000) {
            hits.clear(); // crude memory guard against key flooding
        }
    }
}
