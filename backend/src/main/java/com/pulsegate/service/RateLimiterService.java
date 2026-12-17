package com.pulsegate.service;

import java.util.UUID;

public interface RateLimiterService {
    boolean isAllowed(UUID projectId, String clientIp, int maxRpm);
}
