package com.autohive.listings.domain;

import java.util.EnumSet;
import java.util.Set;

/** Sale listing lifecycle. DRAFT -> PENDING_REVIEW -> ACTIVE <-> PAUSED, with REJECTED, SOLD and REMOVED as exits. */
public enum ListingStatus {
    DRAFT, PENDING_REVIEW, ACTIVE, PAUSED, REJECTED, SOLD, REMOVED;

    private static final Set<ListingStatus> EDITABLE = EnumSet.of(DRAFT, REJECTED, PAUSED, ACTIVE);

    public boolean editable() {
        return EDITABLE.contains(this);
    }

    public boolean canMoveTo(ListingStatus next) {
        return switch (this) {
            case DRAFT -> next == PENDING_REVIEW || next == REMOVED;
            case PENDING_REVIEW -> next == ACTIVE || next == REJECTED || next == REMOVED || next == DRAFT;
            case ACTIVE -> next == PAUSED || next == SOLD || next == REMOVED || next == PENDING_REVIEW;
            case PAUSED -> next == ACTIVE || next == REMOVED || next == SOLD;
            case REJECTED -> next == PENDING_REVIEW || next == DRAFT || next == REMOVED;
            case SOLD, REMOVED -> false;
        };
    }
}
