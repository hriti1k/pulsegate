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
public class RedisRateLimiterService implements RateLimiterService {

    private final StringRedisTemplate redisTemplate;

    @Override
    public boolean isAllowed(UUID projectId, String clientIp, int maxRpm) {
        String key = "rate_limit:" + projectId + ":" + clientIp;
        Long currentCount = redisTemplate.opsForValue().increment(key);

        if (currentCount != null && currentCount == 1) {
            redisTemplate.expire(key, Duration.ofMinutes(1));
        }
        return currentCount != null && currentCount <= maxRpm;
    }
}
