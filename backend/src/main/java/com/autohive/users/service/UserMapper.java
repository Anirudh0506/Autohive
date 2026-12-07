package com.autohive.users.service;

import com.autohive.common.storage.StorageService;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.User;
import com.autohive.users.domain.UserProfile;
import com.autohive.users.dto.UserDto;
import java.util.Comparator;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    private final StorageService storage;

    public UserMapper(StorageService storage) {
        this.storage = storage;
    }

    public UserDto toDto(User u) {
        UserProfile p = u.getProfile();
        return new UserDto(
                u.getId(),
                u.getEmail(),
                u.getPhone(),
                p.getFullName(),
                storage.publicUrl(p.getPhotoKey()),
                p.getCity(),
                p.getBusinessName(),
                p.getGstin(),
                u.getRoles().stream().sorted(Comparator.comparing(Role::ordinal)).toList(),
                u.getEmailVerifiedAt() != null,
                u.getPhoneVerifiedAt() != null,
                p.getDealerStatus(),
                p.getPartnerStatus(),
                u.getStatus(),
                u.getCreatedAt());
    }
}
