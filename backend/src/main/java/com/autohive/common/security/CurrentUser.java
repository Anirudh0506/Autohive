package com.autohive.common.security;

import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Accessors for the authenticated principal taken from the validated access token. */
public final class CurrentUser {

    private CurrentUser() {}

    public static UUID id() {
        UUID id = idOrNull();
        if (id == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED, "Authentication required");
        }
        return id;
    }

    public static UUID idOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            try {
                return UUID.fromString(jwt.getSubject());
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        return null;
    }

    public static List<String> roles() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return List.of();
        }
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList();
    }

    public static boolean hasRole(String role) {
        return roles().contains("ROLE_" + role);
    }
}
