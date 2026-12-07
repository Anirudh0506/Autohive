package com.autohive.auth.service;

import com.autohive.auth.domain.VerificationToken;
import com.autohive.auth.repo.VerificationTokenRepository;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.util.Tokens;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Single-use, expiring, hashed tokens for email verification and password reset. */
@Service
public class VerificationTokenService {

    private final VerificationTokenRepository repo;
    private final Clock clock;

    public VerificationTokenService(VerificationTokenRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    /** Creates a new token and invalidates any outstanding one of the same type for the user. */
    @Transactional
    public String create(UUID userId, VerificationToken.Type type, Duration ttl) {
        Instant now = clock.instant();
        repo.invalidateOutstanding(userId, type, now);
        String raw = Tokens.randomToken();
        VerificationToken t = new VerificationToken();
        t.setUserId(userId);
        t.setType(type);
        t.setTokenHash(Tokens.sha256Hex(raw));
        t.setExpiresAt(now.plus(ttl));
        repo.save(t);
        return raw;
    }

    /** Validates and marks the token used. Returns the owning user id. */
    @Transactional
    public UUID consume(String raw, VerificationToken.Type type) {
        Instant now = clock.instant();
        VerificationToken t = repo.findByTokenHashAndType(Tokens.sha256Hex(raw), type)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_TOKEN, "This link is invalid or has expired."));
        if (t.getUsedAt() != null || !t.getExpiresAt().isAfter(now)) {
            throw new AppException(ErrorCode.INVALID_TOKEN, "This link is invalid or has expired.");
        }
        t.setUsedAt(now);
        return t.getUserId();
    }
}
