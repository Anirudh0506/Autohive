package com.autohive.bookings.domain;

import java.util.EnumSet;
import java.util.Set;

/** PENDING (awaiting host approval) -> PAYMENT_PENDING (vehicle held) -> CONFIRMED -> ACTIVE -> COMPLETED, with CANCELLED and EXPIRED exits. */
public enum BookingStatus {
    PENDING, PAYMENT_PENDING, CONFIRMED, ACTIVE, COMPLETED, CANCELLED, EXPIRED;

    /** Statuses that reserve the vehicle. The database exclusion constraint uses the same set (plus the hold expiry). */
    public static final Set<BookingStatus> BLOCKING = EnumSet.of(PAYMENT_PENDING, CONFIRMED, ACTIVE);

    public boolean canMoveTo(BookingStatus next) {
        return switch (this) {
            case PENDING -> next == PAYMENT_PENDING || next == CANCELLED;
            case PAYMENT_PENDING -> next == CONFIRMED || next == EXPIRED || next == CANCELLED;
            case CONFIRMED -> next == ACTIVE || next == CANCELLED;
            case ACTIVE -> next == COMPLETED;
            // a late payment may revive an expired hold when the vehicle is still free
            case EXPIRED -> next == CONFIRMED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
