package com.autohive.common.ratelimit;

import java.time.Duration;

/** Fixed-window rate limiter. Implementations: Redis (default) and in-memory (tests, redis disabled). */
public interface RateLimiter {

    /** @return true if the call is within the limit and was counted; false if the limit is exhausted. */
    boolean tryAcquire(String key, int limit, Duration window);
}
