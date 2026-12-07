package com.autohive.users.service;

import com.autohive.common.audit.AuditService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.security.CurrentUser;
import com.autohive.users.domain.ApprovalStatus;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.User;
import com.autohive.users.domain.UserStatus;
import com.autohive.users.dto.UserDto;
import com.autohive.users.repo.UserRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

    private final UserRepository users;
    private final UserMapper mapper;
    private final SessionRevoker sessions;
    private final AuditService audit;

    public AdminUserService(UserRepository users, UserMapper mapper, SessionRevoker sessions, AuditService audit) {
        this.users = users;
        this.mapper = mapper;
        this.sessions = sessions;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<UserDto> search(String q, Role role, UserStatus status, Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> {
            var predicates = new ArrayList<Predicate>();
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("email")), like, '\\'),
                        cb.like(root.get("phone"), like, '\\'),
                        cb.like(cb.lower(root.join("profile").get("fullName")), like, '\\')));
            }
            if (role != null) {
                predicates.add(cb.isMember(role, root.<java.util.Set<Role>>get("roles")));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return users.findAll(spec, pageable).map(mapper::toDto);
    }

    @Transactional(readOnly = true)
    public UserDto get(UUID id) {
        return mapper.toDto(load(id));
    }

    @Transactional
    public UserDto grantRole(UUID id, Role role) {
        User u = loadOther(id);
        if (u.getRoles().add(role)) {
            audit.record("ROLE_GRANTED", "User", id, null, Map.of("role", role.name()));
        }
        return mapper.toDto(u);
    }

    @Transactional
    public UserDto revokeRole(UUID id, Role role) {
        if (role == Role.CUSTOMER) {
            throw new AppException(ErrorCode.INVALID_STATE, "The CUSTOMER role cannot be revoked");
        }
        User u = loadOther(id);
        if (u.getRoles().remove(role)) {
            audit.record("ROLE_REVOKED", "User", id, Map.of("role", role.name()), null);
        }
        return mapper.toDto(u);
    }

    @Transactional
    public UserDto suspend(UUID id) {
        User u = loadOther(id);
        UserStatus before = u.getStatus();
        u.setStatus(UserStatus.SUSPENDED);
        sessions.revokeAllSessions(id);
        audit.record("USER_SUSPENDED", "User", id, Map.of("status", before.name()), Map.of("status", "SUSPENDED"));
        return mapper.toDto(u);
    }

    @Transactional
    public UserDto reactivate(UUID id) {
        User u = loadOther(id);
        UserStatus before = u.getStatus();
        u.setStatus(UserStatus.ACTIVE);
        u.setDeactivatedAt(null);
        audit.record("USER_REACTIVATED", "User", id, Map.of("status", before.name()), Map.of("status", "ACTIVE"));
        return mapper.toDto(u);
    }

    /** Approves or rejects a pending dealer / rental partner application. Approval grants the role. */
    @Transactional
    public UserDto decideApplication(UUID id, Role capability, boolean approve) {
        if (capability != Role.DEALER && capability != Role.RENTAL_PARTNER) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Only DEALER and RENTAL_PARTNER need approval");
        }
        User u = load(id);
        var profile = u.getProfile();
        ApprovalStatus current = capability == Role.DEALER ? profile.getDealerStatus() : profile.getPartnerStatus();
        if (current != ApprovalStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_STATE, "No pending application for " + capability);
        }
        ApprovalStatus next = approve ? ApprovalStatus.VERIFIED : ApprovalStatus.REJECTED;
        if (capability == Role.DEALER) {
            profile.setDealerStatus(next);
        } else {
            profile.setPartnerStatus(next);
        }
        if (approve) {
            u.getRoles().add(capability);
        }
        audit.record(
                approve ? "APPLICATION_APPROVED" : "APPLICATION_REJECTED",
                "User",
                id,
                Map.of("capability", capability.name(), "status", current.name()),
                Map.of("capability", capability.name(), "status", next.name()));
        return mapper.toDto(u);
    }

    private User load(UUID id) {
        return users.findById(id).orElseThrow(() -> AppException.notFound("User"));
    }

    /** Admins cannot modify their own roles/status (prevents accidental lock-out and self-escalation trails). */
    private User loadOther(UUID id) {
        if (id.equals(CurrentUser.idOrNull())) {
            throw new AppException(ErrorCode.INVALID_STATE, "You cannot change your own roles or status");
        }
        return load(id);
    }
}
