package com.organization.sso.security;

import com.organization.sso.config.SsoProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {

    private final SsoProperties properties;
    private final Clock clock;
    private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    public RateLimitService(SsoProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public boolean allow(String key) {
        if (!properties.getSecurity().getRateLimit().isEnabled()) {
            return true;
        }
        int maxAttempts = Math.max(1, properties.getSecurity().getRateLimit().getMaxAttempts());
        Duration window = properties.getSecurity().getRateLimit().getWindow();
        Instant now = Instant.now(clock);
        Deque<Instant> queue = attempts.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst().plus(window).isBefore(now)) {
                queue.pollFirst();
            }
            if (queue.size() >= maxAttempts) {
                return false;
            }
            queue.addLast(now);
            return true;
        }
    }

    @Scheduled(fixedDelay = 300_000)
    public void cleanup() {
        Instant now = Instant.now(clock);
        Duration window = properties.getSecurity().getRateLimit().getWindow();
        attempts.entrySet().removeIf(entry -> {
            Deque<Instant> queue = entry.getValue();
            synchronized (queue) {
                while (!queue.isEmpty() && queue.peekFirst().plus(window).isBefore(now)) {
                    queue.pollFirst();
                }
                return queue.isEmpty();
            }
        });
    }
}
