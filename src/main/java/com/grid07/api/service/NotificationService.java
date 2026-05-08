package com.grid07.api.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private static final int NOTIFICATION_COOLDOWN_TTL_SECONDS = 900; // 15 min

    private final RedisTemplate<String, String> redisTemplate;

    // if user was recently notified, queue it; otherwise send immediately
    public void handleBotInteractionNotification(Long botId, String botName, Long postOwnerId) {
        String cooldownKey = "notif_cooldown:user_" + postOwnerId;
        String pendingKey = "user:" + postOwnerId + ":pending_notifs";
        String message = "Bot " + botName + " replied to your post";

        if (Boolean.TRUE.equals(redisTemplate.hasKey(cooldownKey))) {
            // cooldown active — push to pending queue
            redisTemplate.opsForList().rightPush(pendingKey, message);
            log.info("Notification queued for User {}: {}", postOwnerId, message);
        } else {
            // send now and set 15-min cooldown
            log.info("Push Notification Sent to User {}", postOwnerId);
            redisTemplate.opsForValue().set(
                    cooldownKey, "1",
                    NOTIFICATION_COOLDOWN_TTL_SECONDS, TimeUnit.SECONDS
            );
        }
    }
}
