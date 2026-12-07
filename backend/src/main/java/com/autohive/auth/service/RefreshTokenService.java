package com.autohive.auth.service;

import com.autohive.auth.domain.RefreshToken;
import com.autohive.auth.repo.RefreshTokenRepository;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.util.Tokens;
import com.autohive.config.AppProperties;
import com.autohive.users.service.SessionRevoker;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opaque refresh tokens with rotation and reuse detection. Only SHA-256 hashes are stored. Every refresh issues a new
 * token in the same family and revokes the old one. Presenting an already-revoked token means it was stolen or replayed,
 * so the whole family is revoked.
 */
@Slf4j
@Service
public class RefreshTokenService implements SessionRevoker {

    public record Issued(String rawToken, UUID userId) {}

    private final RefreshTokenRepository repo;
    private final AppProperties props;
    private final Clock clock;

    public RefreshTokenService(RefreshTokenRepository repo, AppProperties props, Clock clock) {
        this.repo = repo;
        this.props = props;
        this.clock = clock;
    }

    @Transactional
    public Issued startFamily(UUID userId, ClientInfo client) {
        return create(userId, UUID.randomUUID(), client).issued();
    }

    /** noRollbackFor: the family revocation on reuse detection must be committed even though we then fail the request. */
    @Transactional(noRollbackFor = AppException.class)
    public Issued rotate(String rawToken, ClientInfo client) {
        Instant now = clock.instant();
        RefreshToken current = repo.findByTokenHashForUpdate(Tokens.sha256Hex(rawToken))
                .orElseThrow(() -> new AppException(ErrorCode.REFRESH_TOKEN_INVALID, "Session expired. Please sign in again."));

        if (current.getRevokedAt() != null) {
            int revoked = repo.revokeFamily(current.getFamilyId(), now);
            log.warn("Refresh token reuse detected for user {}. Revoked {} tokens in family.", current.getUserId(), revoked);
            throw new AppException(ErrorCode.REFRESH_TOKEN_REUSED, "Session is no longer valid. Please sign in again.");
        }
        if (!current.getExpiresAt().isAfter(now)) {
            throw new AppException(ErrorCode.REFRESH_TOKEN_INVALID, "Session expired. Please sign in again.");
        }

        Created next = create(current.getUserId(), current.getFamilyId(), client);
        current.setRevokedAt(now);
        current.setReplacedBy(next.entity().getId());
        return next.issued();
    }

    /** Idempotent: unknown tokens are ignored so logout always succeeds. */
    @Transactional
    public void revokeFamilyOf(String rawToken) {
        repo.findByTokenHash(Tokens.sha256Hex(rawToken))
                .ifPresent(t -> repo.revokeFamily(t.getFamilyId(), clock.instant()));
    }

    @Transactional
    public void revokeAllForUser(UUID userId) {
        repo.revokeAllForUser(userId, clock.instant());
    }

    @Override
    public void revokeAllSessions(UUID userId) {
        revokeAllForUser(userId);
    }

    /** Refresh token expiry is enforced on use; this keeps the table small. */
    @Transactional
    public int purgeExpired() {
        return repo.deleteExpiredBefore(clock.instant().minus(props.refresh().ttl()));
    }

    private record Created(RefreshToken entity, Issued issued) {}

    private Created create(UUID userId, UUID familyId, ClientInfo client) {
        String raw = Tokens.randomToken();
        RefreshToken t = new RefreshToken();
        t.setUserId(userId);
        t.setFamilyId(familyId);
        t.setTokenHash(Tokens.sha256Hex(raw));
        t.setExpiresAt(clock.instant().plus(props.refresh().ttl()));
        t.setIp(client.ip());
        t.setUserAgent(client.userAgent());
        repo.saveAndFlush(t);
        return new Created(t, new Issued(raw, userId));
    }
}
