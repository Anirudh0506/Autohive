package com.autohive.auth.service;

import com.autohive.auth.domain.VerificationToken;
import com.autohive.auth.dto.AuthResponse;
import com.autohive.auth.dto.ForgotPasswordRequest;
import com.autohive.auth.dto.LoginRequest;
import com.autohive.auth.dto.RegisterRequest;
import com.autohive.auth.dto.ResetPasswordRequest;
import com.autohive.common.audit.AuditService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.mail.EmailSender;
import com.autohive.common.util.PhoneNumbers;
import com.autohive.config.AppProperties;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.User;
import com.autohive.users.domain.UserProfile;
import com.autohive.users.domain.UserStatus;
import com.autohive.users.repo.UserRepository;
import com.autohive.users.service.UserMapper;
import java.time.Clock;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AccessTokenService accessTokens;
    private final RefreshTokenService refreshTokens;
    private final VerificationTokenService verification;
    private final OtpService otp;
    private final EmailSender email;
    private final UserMapper mapper;
    private final AuditService audit;
    private final AppProperties props;
    private final Clock clock;

    /** Compared against when the account does not exist so response time does not reveal whether it does. */
    private final String dummyHash;

    public AuthService(
            UserRepository users,
            PasswordEncoder encoder,
            AccessTokenService accessTokens,
            RefreshTokenService refreshTokens,
            VerificationTokenService verification,
            OtpService otp,
            EmailSender email,
            UserMapper mapper,
            AuditService audit,
            AppProperties props,
            Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.verification = verification;
        this.otp = otp;
        this.email = email;
        this.mapper = mapper;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    // ---- registration and login ----

    @Transactional
    public AuthSession register(RegisterRequest req, ClientInfo client) {
        String emailAddr = normalizeEmail(req.email());
        String phone = PhoneNumbers.normalize(req.phone())
                .orElseThrow(() -> AppException.fieldError("phone", "Enter a valid 10-digit Indian mobile number"));

        if (users.existsByEmail(emailAddr)) {
            throw new AppException(ErrorCode.CONFLICT, "An account with this email already exists");
        }
        if (users.existsByPhone(phone)) {
            throw new AppException(ErrorCode.CONFLICT, "An account with this mobile number already exists");
        }

        User user = new User();
        user.setEmail(emailAddr);
        user.setPhone(phone);
        user.setPasswordHash(encoder.encode(req.password()));
        user.setRoles(EnumSet.of(Role.CUSTOMER));
        UserProfile profile = new UserProfile();
        profile.setUser(user);
        profile.setFullName(req.fullName().trim());
        user.setProfile(profile);
        users.saveAndFlush(user);

        sendVerificationEmail(user);
        audit.recordAs(user.getId(), "USER_REGISTERED", "User", user.getId(), Map.of("email", emailAddr));
        return startSession(user, client);
    }

    @Transactional
    public AuthSession login(LoginRequest req, ClientInfo client) {
        Optional<User> found = findByIdentifier(req.identifier());
        if (found.isEmpty()) {
            encoder.matches(req.password(), dummyHash);
            throw invalidCredentials();
        }
        User user = found.get();
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            throw invalidCredentials();
        }
        assertActive(user);
        return startSession(user, client);
    }

    // ---- OTP login ----

    /** Always completes silently for unknown/unverified numbers so the endpoint cannot be used to enumerate accounts. */
    @Transactional(readOnly = true)
    public void requestLoginOtp(String rawPhone) {
        String phone = PhoneNumbers.normalize(rawPhone).orElseThrow(() -> AppException.fieldError("phone", "Invalid mobile number"));
        users.findByPhone(phone)
                .filter(u -> u.isActive() && u.getPhoneVerifiedAt() != null)
                .ifPresent(u -> otp.issue(OtpService.Purpose.LOGIN, phone));
    }

    @Transactional
    public AuthSession verifyLoginOtp(String rawPhone, String code, ClientInfo client) {
        String phone = PhoneNumbers.normalize(rawPhone).orElseThrow(() -> AppException.fieldError("phone", "Invalid mobile number"));
        otp.verify(OtpService.Purpose.LOGIN, phone, code);
        User user = users.findByPhone(phone)
                .filter(u -> u.getPhoneVerifiedAt() != null)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_OTP, "The code is incorrect or has expired."));
        assertActive(user);
        return startSession(user, client);
    }

    // ---- phone verification (authenticated user) ----

    @Transactional(readOnly = true)
    public void requestPhoneVerification(UUID userId) {
        User user = load(userId);
        if (user.getPhoneVerifiedAt() != null) {
            throw new AppException(ErrorCode.INVALID_STATE, "Mobile number is already verified");
        }
        otp.issue(OtpService.Purpose.VERIFY_PHONE, user.getPhone());
    }

    @Transactional
    public void confirmPhoneVerification(UUID userId, String code) {
        User user = load(userId);
        otp.verify(OtpService.Purpose.VERIFY_PHONE, user.getPhone(), code);
        user.setPhoneVerifiedAt(clock.instant());
        audit.recordAs(userId, "PHONE_VERIFIED", "User", userId, null);
    }

    // ---- refresh and logout ----

    @Transactional(noRollbackFor = AppException.class)
    public AuthSession refresh(String rawRefreshToken, ClientInfo client) {
        RefreshTokenService.Issued issued = refreshTokens.rotate(rawRefreshToken, client);
        User user = users.findById(issued.userId())
                .orElseThrow(() -> new AppException(ErrorCode.REFRESH_TOKEN_INVALID, "Session expired. Please sign in again."));
        if (!user.isActive()) {
            refreshTokens.revokeAllForUser(user.getId());
            throw new AppException(ErrorCode.ACCOUNT_DISABLED, "This account is not active");
        }
        return buildSession(user, issued.rawToken());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokens.revokeFamilyOf(rawRefreshToken);
        }
    }

    // ---- email verification ----

    @Transactional
    public void resendVerificationEmail(UUID userId) {
        User user = load(userId);
        if (user.getEmailVerifiedAt() != null) {
            throw new AppException(ErrorCode.INVALID_STATE, "Email is already verified");
        }
        sendVerificationEmail(user);
    }

    @Transactional
    public void verifyEmail(String token) {
        UUID userId = verification.consume(token, VerificationToken.Type.EMAIL);
        User user = load(userId);
        if (user.getEmailVerifiedAt() == null) {
            user.setEmailVerifiedAt(clock.instant());
            audit.recordAs(userId, "EMAIL_VERIFIED", "User", userId, null);
        }
    }

    // ---- password reset ----

    /** Always succeeds from the caller's perspective (no account enumeration). */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest req) {
        users.findByEmail(normalizeEmail(req.email())).filter(User::isActive).ifPresent(user -> {
            String token = verification.create(user.getId(), VerificationToken.Type.PASSWORD_RESET, props.tokens().passwordResetTtl());
            String link = props.frontendBaseUrl() + "/reset-password?token=" + token;
            email.send(
                    user.getEmail(),
                    "Reset your AutoHive password",
                    "Hi " + user.getProfile().getFullName() + ",\n\nUse this link to set a new password (valid for "
                            + props.tokens().passwordResetTtl().toMinutes() + " minutes):\n" + link
                            + "\n\nIf you did not request this, you can ignore this email.");
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        UUID userId = verification.consume(req.token(), VerificationToken.Type.PASSWORD_RESET);
        User user = load(userId);
        user.setPasswordHash(encoder.encode(req.newPassword()));
        refreshTokens.revokeAllForUser(userId);
        audit.recordAs(userId, "PASSWORD_RESET", "User", userId, null);
    }

    // ---- internals ----

    private AuthSession startSession(User user, ClientInfo client) {
        user.setLastLoginAt(clock.instant());
        RefreshTokenService.Issued issued = refreshTokens.startFamily(user.getId(), client);
        return buildSession(user, issued.rawToken());
    }

    private AuthSession buildSession(User user, String rawRefresh) {
        AuthResponse body = new AuthResponse(accessTokens.issue(user), "Bearer", accessTokens.ttlSeconds(), mapper.toDto(user));
        return new AuthSession(body, rawRefresh, props.refresh().ttl());
    }

    private void sendVerificationEmail(User user) {
        String token = verification.create(user.getId(), VerificationToken.Type.EMAIL, props.tokens().emailVerificationTtl());
        String link = props.frontendBaseUrl() + "/verify-email?token=" + token;
        email.send(
                user.getEmail(),
                "Verify your AutoHive email",
                "Welcome to AutoHive, " + user.getProfile().getFullName() + "!\n\nConfirm your email address:\n" + link
                        + "\n\nThis link is valid for " + props.tokens().emailVerificationTtl().toHours() + " hours.");
    }

    private Optional<User> findByIdentifier(String identifier) {
        String id = identifier.trim();
        if (id.contains("@")) {
            return users.findByEmail(normalizeEmail(id));
        }
        return PhoneNumbers.normalize(id).flatMap(users::findByPhone);
    }

    private void assertActive(User user) {
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new AppException(ErrorCode.ACCOUNT_DISABLED, "This account has been suspended. Contact support.");
        }
        if (user.getStatus() == UserStatus.DEACTIVATED) {
            throw new AppException(ErrorCode.ACCOUNT_DISABLED, "This account has been deactivated.");
        }
    }

    private User load(UUID id) {
        return users.findById(id).orElseThrow(() -> AppException.notFound("User"));
    }

    private static AppException invalidCredentials() {
        return new AppException(ErrorCode.INVALID_CREDENTIALS, "Incorrect email/mobile or password");
    }

    static String normalizeEmail(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT);
    }
}
