package com.autohive.auth.service;

import java.time.Duration;
import java.util.Optional;

/** Short-lived OTP storage. Only a keyed hash of the code is stored. */
public interface OtpStore {

    record Entry(String hash, int attempts) {}

    void put(String key, String hash, Duration ttl);

    Optional<Entry> get(String key);

    /** @return attempts including this one */
    int incrementAttempts(String key);

    void delete(String key);
}
