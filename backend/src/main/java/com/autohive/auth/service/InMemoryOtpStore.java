package com.autohive.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "autohive.redis.enabled", havingValue = "false")
public class InMemoryOtpStore implements OtpStore {

    private static final class Record {
        final String hash;
        final Instant expiresAt;
        int attempts;

        Record(String hash, Instant expiresAt) {
            this.hash = hash;
            this.expiresAt = expiresAt;
        }
    }

    private final ConcurrentHashMap<String, Record> data = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryOtpStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void put(String key, String hash, Duration ttl) {
        data.put(key, new Record(hash, clock.instant().plus(ttl)));
    }

    @Override
    public Optional<Entry> get(String key) {
        Record r = data.get(key);
        if (r == null || !r.expiresAt.isAfter(clock.instant())) {
            data.remove(key);
            return Optional.empty();
        }
        return Optional.of(new Entry(r.hash, r.attempts));
    }

    @Override
    public synchronized int incrementAttempts(String key) {
        Record r = data.get(key);
        return r == null ? 0 : ++r.attempts;
    }

    @Override
    public void delete(String key) {
        data.remove(key);
    }
}
