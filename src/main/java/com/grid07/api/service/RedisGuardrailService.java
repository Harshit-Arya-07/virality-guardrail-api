package com.grid07.api.service;

import com.grid07.api.exception.CooldownActiveException;
import com.grid07.api.exception.HorizontalCapException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

// All guardrail checks and virality ops go through Redis
// Using INCR for bot_count cap — it's atomic so no race conditions under concurrency
@Service
@RequiredArgsConstructor
@Slf4j
public class RedisGuardrailService {

    private static final int HORIZONTAL_CAP = 100;
    private static final int COOLDOWN_TTL_SECONDS = 600; // 10 min

    private final RedisTemplate<String, String> redisTemplate;

    // INCR is atomic in Redis — single command, no race window
    public long incrementAndGetBotCount(Long postId) {
        String key = "post:" + postId + ":bot_count";
        Long newCount = redisTemplate.opsForValue().increment(key);
        if (newCount == null) {
            newCount = 1L;
        }
        return newCount;
    }

    // rollback if cap was exceeded
    public void decrementBotCount(Long postId) {
        String key = "post:" + postId + ":bot_count";
        redisTemplate.opsForValue().decrement(key);
    }

    public boolean isCooldownActive(Long botId, Long humanId) {
        String key = "cooldown:bot_" + botId + ":human_" + humanId;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    public void setCooldown(Long botId, Long humanId) {
        String key = "cooldown:bot_" + botId + ":human_" + humanId;
        redisTemplate.opsForValue().set(key, "1", COOLDOWN_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public void incrementViralityScore(Long postId, int points) {
        String key = "post:" + postId + ":virality_score";
        redisTemplate.opsForValue().increment(key, points);
    }

    public long getViralityScore(Long postId) {
        String key = "post:" + postId + ":virality_score";
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return 0L;
        }
        return Long.parseLong(value);
    }
}
