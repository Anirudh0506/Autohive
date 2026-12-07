package com.autohive.users.dto;

import com.autohive.users.domain.ApprovalStatus;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** API view of a user. Never includes password hash, tokens or internal storage keys. */
public record UserDto(
        UUID id,
        String email,
        String phone,
        String fullName,
        String photoUrl,
        String city,
        String businessName,
        String gstin,
        List<Role> roles,
        boolean emailVerified,
        boolean phoneVerified,
        ApprovalStatus dealerStatus,
        ApprovalStatus partnerStatus,
        UserStatus status,
        Instant createdAt) {}
