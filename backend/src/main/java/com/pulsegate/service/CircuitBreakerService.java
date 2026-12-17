package com.pulsegate.service;

import java.util.UUID;

public interface CircuitBreakerService {
    String getState(UUID projectId);
    void recordSuccess(UUID projectId);
    void recordFailure(UUID projectId, int threshold, int cooldownSec);
    void reset(UUID projectId);
}
