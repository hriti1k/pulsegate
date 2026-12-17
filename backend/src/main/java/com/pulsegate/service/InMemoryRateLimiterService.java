package com.pulsegate.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Profile({"demo", "cloud"})
public class InMemoryRateLimiterService implements RateLimiterService {

    private static class WindowCounter {
        long windowStartMs;
        AtomicInteger count;
        WindowCounter(long start) {
            this.windowStartMs = start;
            this.count = new AtomicInteger(0);
        }
    }

    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    @Override
    public boolean isAllowed(UUID projectId, String clientIp, int maxRpm) {
        String key = projectId + ":" + clientIp;
        long now = System.currentTimeMillis();

        WindowCounter wc = counters.compute(key, (k, existing) -> {
            if (existing == null || now - existing.windowStartMs >= 60_000) {
                return new WindowCounter(now);
            }
            return existing;
        });

        return wc.count.incrementAndGet() <= maxRpm;
    }
}
