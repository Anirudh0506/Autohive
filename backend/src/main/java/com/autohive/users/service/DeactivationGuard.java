package com.autohive.users.service;

import java.util.Optional;
import java.util.UUID;

/**
 * Extension point: modules that own user-linked state (bookings, holds, payouts) implement this to block account
 * deactivation while the user has obligations. Returns a human-readable reason when blocked.
 */
public interface DeactivationGuard {
    Optional<String> blockingReason(UUID userId);
}
