package com.pulsegate.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Profile({"demo", "cloud"})
public class InMemoryCircuitBreakerService implements CircuitBreakerService {

    private final ConcurrentHashMap<UUID, AtomicInteger> failureCounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Long> openUntilMs = new ConcurrentHashMap<>();

    @Override
    public String getState(UUID projectId) {
        Long expiry = openUntilMs.get(projectId);
        if (expiry == null) return "CLOSED";
        if (System.currentTimeMillis() > expiry) {
            openUntilMs.remove(projectId);
            failureCounts.remove(projectId);
            return "CLOSED";
        }
        return "OPEN";
    }

    @Override
    public void recordSuccess(UUID projectId) {
        failureCounts.remove(projectId);
        openUntilMs.remove(projectId);
    }

    @Override
    public void recordFailure(UUID projectId, int threshold, int cooldownSec) {
        int fails = failureCounts.computeIfAbsent(projectId, k -> new AtomicInteger(0)).incrementAndGet();
        if (fails >= threshold) {
            openUntilMs.put(projectId, System.currentTimeMillis() + (cooldownSec * 1000L));
        }
    }

    @Override
    public void reset(UUID projectId) {
        failureCounts.remove(projectId);
        openUntilMs.remove(projectId);
    }
}
