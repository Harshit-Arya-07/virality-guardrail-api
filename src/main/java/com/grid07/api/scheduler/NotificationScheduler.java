package com.grid07.api.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// runs every 5 min — drains pending notification queues from redis
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationScheduler {

    private static final Pattern PENDING_KEY_PATTERN =
            Pattern.compile("^user:(\\d+):pending_notifs$");

    private final RedisTemplate<String, String> redisTemplate;

    @Scheduled(fixedRate = 300000)
    public void sweepPendingNotifications() {
        log.info("Notification sweeper started");

        Set<String> keys = scanForPendingKeys();

        for (String key : keys) {
            processNotificationKey(key);
        }

        log.info("Notification sweeper completed");
    }

    private Set<String> scanForPendingKeys() {
        Set<String> keys = new HashSet<>();
        ScanOptions scanOptions = ScanOptions.scanOptions()
                .match("user:*:pending_notifs")
                .count(100)
                .build();

        // using RedisCallback with SCAN — avoids cursor lifecycle issues
        redisTemplate.execute((RedisConnection connection) -> {
            Cursor<byte[]> cursor = connection.scan(scanOptions);
            while (cursor.hasNext()) {
                keys.add(new String(cursor.next()));
            }
            return null;
        });

        return keys;
    }

    private void processNotificationKey(String key) {
        Matcher matcher = PENDING_KEY_PATTERN.matcher(key);
        if (!matcher.matches()) {
            return;
        }

        // grab all pending messages and clear the list
        List<String> messages = redisTemplate.opsForList().range(key, 0, -1);
        if (messages == null || messages.isEmpty()) {
            return;
        }

        redisTemplate.delete(key);

        int count = messages.size();
        if (count == 1) {
            log.info("Summarized Push Notification: {}", messages.get(0));
        } else {
            log.info("Summarized Push Notification: {} and {} others interacted with your posts.",
                    messages.get(0), count - 1);
        }
    }
}
