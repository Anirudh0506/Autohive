package com.autohive.users.domain;

/** Onboarding state for capabilities that need admin approval (dealer, rental partner). */
public enum ApprovalStatus {
    NONE,
    PENDING,
    VERIFIED,
    REJECTED
}
