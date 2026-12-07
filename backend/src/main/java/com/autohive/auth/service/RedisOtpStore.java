package com.autohive.auth.service;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "autohive.redis.enabled", havingValue = "true", matchIfMissing = true)
public class RedisOtpStore implements OtpStore {

    private static final String PREFIX = "otp:";
    private final StringRedisTemplate redis;

    public RedisOtpStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void put(String key, String hash, Duration ttl) {
        String k = PREFIX + key;
        redis.opsForHash().putAll(k, Map.of("hash", hash, "attempts", "0"));
        redis.expire(k, ttl);
    }

    @Override
    public Optional<Entry> get(String key) {
        Map<Object, Object> m = redis.opsForHash().entries(PREFIX + key);
        if (m.isEmpty() || m.get("hash") == null) {
            return Optional.empty();
        }
        return Optional.of(new Entry(m.get("hash").toString(), Integer.parseInt(m.get("attempts").toString())));
    }

    @Override
    public int incrementAttempts(String key) {
        Long n = redis.opsForHash().increment(PREFIX + key, "attempts", 1);
        return n == null ? 0 : n.intValue();
    }

    @Override
    public void delete(String key) {
        redis.delete(PREFIX + key);
    }
}
