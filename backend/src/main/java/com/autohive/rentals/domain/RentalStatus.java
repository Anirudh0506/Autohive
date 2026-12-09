package com.autohive.rentals.domain;

public enum RentalStatus {
    DRAFT, PENDING_VERIFICATION, ACTIVE, PAUSED, REJECTED;

    public boolean editable() {
        return this != PENDING_VERIFICATION;
    }
}
