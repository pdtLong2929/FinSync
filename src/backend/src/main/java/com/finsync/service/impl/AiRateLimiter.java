package com.finsync.service.impl;

import com.finsync.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/** Atomic daily rate limiter for AI generation requests; fails closed when Redis is unavailable. */
@Component
public class AiRateLimiter {

    private static final long TTL_SECONDS = 86_400L;
    private static final DefaultRedisScript<Long> INCR_WITH_TTL = new DefaultRedisScript<>(
            "local c = redis.call('INCR', KEYS[1]); "
                    + "if c == 1 then redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1])); end; "
                    + "return c;",
            Long.class
    );

    private final StringRedisTemplate redis;
    private final int dailyLimit;

    public AiRateLimiter(
            StringRedisTemplate redis,
            @Value("${finsync.ai.daily-limit:5}") int dailyLimit
    ) {
        this.redis = redis;
        this.dailyLimit = Math.max(1, dailyLimit);
    }

    public void consumeOrThrow(UUID userId, String timeZone) {
        LocalDate userDate = NotificationKeys.resolveRecipientDate(timeZone, Instant.now());
        String key = "ai:rate:" + userId + ":" + userDate;
        Long count;
        try {
            count = redis.execute(INCR_WITH_TTL, List.of(key), Long.toString(TTL_SECONDS));
        } catch (RuntimeException ex) {
            throw new ApiException(503, "AI_RATE_LIMIT_UNAVAILABLE",
                    "AI rate limiting service unavailable");
        }
        if (count == null) {
            throw new ApiException(503, "AI_RATE_LIMIT_UNAVAILABLE",
                    "AI rate limiting service unavailable");
        }
        if (count > dailyLimit) {
            throw new ApiException(429, "AI_RATE_LIMIT_EXCEEDED",
                    "Daily AI analysis limit (" + dailyLimit + ") reached; please try again tomorrow");
        }
    }

    public int getRemainingQuota(UUID userId, String timeZone) {
        LocalDate userDate = NotificationKeys.resolveRecipientDate(timeZone, Instant.now());
        String key = "ai:rate:" + userId + ":" + userDate;
        try {
            String raw = redis.opsForValue().get(key);
            long used = raw == null ? 0L : Long.parseLong(raw);
            return (int) Math.max(0L, dailyLimit - used);
        } catch (RuntimeException ex) {
            throw new ApiException(503, "AI_RATE_LIMIT_UNAVAILABLE",
                    "AI rate limiting service unavailable");
        }
    }
}
