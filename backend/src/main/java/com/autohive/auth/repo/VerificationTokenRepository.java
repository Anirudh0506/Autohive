package com.autohive.auth.repo;

import com.autohive.auth.domain.VerificationToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface VerificationTokenRepository extends JpaRepository<VerificationToken, UUID> {

    Optional<VerificationToken> findByTokenHashAndType(String tokenHash, VerificationToken.Type type);

    @Modifying
    @Query("update VerificationToken v set v.usedAt = :now where v.userId = :userId and v.type = :type and v.usedAt is null")
    int invalidateOutstanding(UUID userId, VerificationToken.Type type, Instant now);
}
