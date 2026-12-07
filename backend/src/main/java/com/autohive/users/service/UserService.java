package com.autohive.users.service;

import com.autohive.common.audit.AuditService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.storage.StorageService;
import com.autohive.common.storage.StorageService.Bucket;
import com.autohive.common.storage.StorageService.PresignedUpload;
import com.autohive.users.domain.ApprovalStatus;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.User;
import com.autohive.users.domain.UserProfile;
import com.autohive.users.domain.UserStatus;
import com.autohive.users.dto.BusinessApplicationRequest;
import com.autohive.users.dto.ChangePasswordRequest;
import com.autohive.users.dto.PhotoConfirmRequest;
import com.autohive.users.dto.PhotoUploadRequest;
import com.autohive.users.dto.UpdateProfileRequest;
import com.autohive.users.dto.UserDto;
import com.autohive.users.repo.UserRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Map<String, String> EXTENSIONS = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");

    private final UserRepository users;
    private final UserMapper mapper;
    private final PasswordEncoder encoder;
    private final StorageService storage;
    private final SessionRevoker sessions;
    private final List<DeactivationGuard> guards;
    private final AuditService audit;
    private final Clock clock;

    public UserService(
            UserRepository users,
            UserMapper mapper,
            PasswordEncoder encoder,
            StorageService storage,
            SessionRevoker sessions,
            List<DeactivationGuard> guards,
            AuditService audit,
            Clock clock) {
        this.users = users;
        this.mapper = mapper;
        this.encoder = encoder;
        this.storage = storage;
        this.sessions = sessions;
        this.guards = guards;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public UserDto getMe(UUID userId) {
        return mapper.toDto(load(userId));
    }

    @Transactional
    public UserDto updateProfile(UUID userId, UpdateProfileRequest req) {
        User u = load(userId);
        UserProfile p = u.getProfile();
        p.setFullName(req.fullName().trim());
        p.setCity(blankToNull(req.city()));
        p.setDateOfBirth(req.dateOfBirth());
        return mapper.toDto(u);
    }

    @Transactional(readOnly = true)
    public PresignedUpload requestPhotoUpload(UUID userId, PhotoUploadRequest req) {
        load(userId);
        String key = "users/%s/avatar/%s.%s".formatted(userId, UUID.randomUUID(), EXTENSIONS.get(req.contentType()));
        return storage.presignUpload(Bucket.PUBLIC, key, req.contentType(), req.sizeBytes());
    }

    @Transactional
    public UserDto confirmPhoto(UUID userId, PhotoConfirmRequest req) {
        String key = req.key();
        // The client may only confirm objects under its own avatar prefix (prevents pointing at other users' files).
        if (!key.startsWith("users/%s/avatar/".formatted(userId)) || key.contains("..")) {
            throw AppException.forbidden("Invalid upload key");
        }
        var info = storage.stat(Bucket.PUBLIC, key)
                .orElseThrow(() -> new AppException(ErrorCode.UNPROCESSABLE, "Upload not found. Please try again."));
        if (info.size() > 5L * 1024 * 1024) {
            storage.delete(Bucket.PUBLIC, key);
            throw new AppException(ErrorCode.UNPROCESSABLE, "Image is too large (max 5 MB).");
        }
        if (!looksLikeImage(storage.readPrefix(Bucket.PUBLIC, key, 12))) {
            storage.delete(Bucket.PUBLIC, key);
            throw new AppException(ErrorCode.UNPROCESSABLE, "File is not a valid JPEG, PNG or WebP image.");
        }
        User u = load(userId);
        String previous = u.getProfile().getPhotoKey();
        u.getProfile().setPhotoKey(key);
        if (previous != null && !previous.equals(key)) {
            try {
                storage.delete(Bucket.PUBLIC, previous);
            } catch (RuntimeException ignored) {
                // Best effort cleanup of the old avatar.
            }
        }
        return mapper.toDto(u);
    }

    /** Individual sellers need no approval. Dealers and rental partners go through admin review. */
    @Transactional
    public UserDto becomeSeller(UUID userId) {
        User u = load(userId);
        if (u.getRoles().add(Role.SELLER)) {
            audit.recordAs(userId, "ROLE_SELF_GRANTED", "User", userId, Map.of("role", Role.SELLER.name()));
        }
        return mapper.toDto(u);
    }

    @Transactional
    public UserDto applyForDealer(UUID userId, BusinessApplicationRequest req) {
        User u = load(userId);
        UserProfile p = u.getProfile();
        if (p.getDealerStatus() == ApprovalStatus.PENDING || p.getDealerStatus() == ApprovalStatus.VERIFIED) {
            throw AppException.conflict("A dealer application already exists for this account");
        }
        p.setBusinessName(req.businessName().trim());
        p.setGstin(blankToNull(req.gstin()));
        p.setDealerStatus(ApprovalStatus.PENDING);
        audit.recordAs(userId, "DEALER_APPLIED", "User", userId, Map.of("businessName", p.getBusinessName()));
        return mapper.toDto(u);
    }

    @Transactional
    public UserDto applyForRentalPartner(UUID userId, BusinessApplicationRequest req) {
        User u = load(userId);
        UserProfile p = u.getProfile();
        if (p.getPartnerStatus() == ApprovalStatus.PENDING || p.getPartnerStatus() == ApprovalStatus.VERIFIED) {
            throw AppException.conflict("A rental partner application already exists for this account");
        }
        p.setBusinessName(req.businessName().trim());
        p.setGstin(blankToNull(req.gstin()));
        p.setPartnerStatus(ApprovalStatus.PENDING);
        audit.recordAs(userId, "PARTNER_APPLIED", "User", userId, Map.of("businessName", p.getBusinessName()));
        return mapper.toDto(u);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest req) {
        User u = load(userId);
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS, "Current password is incorrect");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
        sessions.revokeAllSessions(userId);
        audit.recordAs(userId, "PASSWORD_CHANGED", "User", userId, null);
    }

    @Transactional
    public void deactivate(UUID userId, String password) {
        User u = load(userId);
        if (!encoder.matches(password, u.getPasswordHash())) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS, "Password is incorrect");
        }
        for (DeactivationGuard guard : guards) {
            guard.blockingReason(userId).ifPresent(reason -> {
                throw new AppException(ErrorCode.INVALID_STATE, reason);
            });
        }
        u.setStatus(UserStatus.DEACTIVATED);
        u.setDeactivatedAt(clock.instant());
        sessions.revokeAllSessions(userId);
        audit.recordAs(userId, "ACCOUNT_DEACTIVATED", "User", userId, null);
    }

    private User load(UUID id) {
        return users.findById(id).orElseThrow(() -> AppException.notFound("User"));
    }

    private static boolean looksLikeImage(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return true; // JPEG
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return true; // PNG
        }
        return b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P'; // WebP
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
