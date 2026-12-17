package com.pulsegate.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
@Profile("!demo & !cloud")
@RequiredArgsConstructor
public class RedisCircuitBreakerService implements CircuitBreakerService {

    private final StringRedisTemplate redisTemplate;

    @Override
    public String getState(UUID projectId) {
        String state = redisTemplate.opsForValue().get("cb:state:" + projectId);
        return state != null ? state : "CLOSED";
    }

    @Override
    public void recordSuccess(UUID projectId) {
        redisTemplate.delete("cb:failures:" + projectId);
        redisTemplate.opsForValue().set("cb:state:" + projectId, "CLOSED");
    }

    @Override
    public void recordFailure(UUID projectId, int threshold, int cooldownSec) {
        String failKey = "cb:failures:" + projectId;
        Long failures = redisTemplate.opsForValue().increment(failKey);

        if (failures != null && failures >= threshold) {
            redisTemplate.opsForValue().set(
                "cb:state:" + projectId,
                "OPEN",
                Duration.ofSeconds(cooldownSec)
            );
        }
    }

    @Override
    public void reset(UUID projectId) {
        redisTemplate.delete("cb:failures:" + projectId);
        redisTemplate.opsForValue().set("cb:state:" + projectId, "CLOSED");
    }
}
