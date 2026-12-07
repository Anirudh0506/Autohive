package com.autohive.auth.api;

import com.autohive.auth.dto.AuthResponse;
import com.autohive.auth.dto.ForgotPasswordRequest;
import com.autohive.auth.dto.LoginRequest;
import com.autohive.auth.dto.OtpRequest;
import com.autohive.auth.dto.OtpVerifyRequest;
import com.autohive.auth.dto.PhoneOtpVerifyRequest;
import com.autohive.auth.dto.RegisterRequest;
import com.autohive.auth.dto.ResetPasswordRequest;
import com.autohive.auth.dto.TokenRequest;
import com.autohive.auth.service.AuthService;
import com.autohive.auth.service.AuthSession;
import com.autohive.auth.service.ClientInfo;
import com.autohive.common.api.ApiError;
import com.autohive.common.api.ApiResponse;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Authentication")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;
    private final RefreshCookies cookies;

    public AuthController(AuthService auth, RefreshCookies cookies) {
        this.auth = auth;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest req, HttpServletRequest http) {
        return withSession(HttpStatus.CREATED, auth.register(req, ClientInfo.from(http)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return withSession(HttpStatus.OK, auth.login(req, ClientInfo.from(http)));
    }

    @PostMapping("/otp/login/request")
    public ResponseEntity<ApiResponse<Void>> requestLoginOtp(@Valid @RequestBody OtpRequest req) {
        auth.requestLoginOtp(req.phone());
        return ResponseEntity.accepted().body(ApiResponse.ok());
    }

    @PostMapping("/otp/login/verify")
    public ResponseEntity<ApiResponse<AuthResponse>> verifyLoginOtp(@Valid @RequestBody OtpVerifyRequest req, HttpServletRequest http) {
        return withSession(HttpStatus.OK, auth.verifyLoginOtp(req.phone(), req.otp(), ClientInfo.from(http)));
    }

    /** Authenticated: sends an OTP to the caller's own registered number. */
    @PostMapping("/phone/otp/request")
    public ResponseEntity<ApiResponse<Void>> requestPhoneOtp() {
        auth.requestPhoneVerification(CurrentUser.id());
        return ResponseEntity.accepted().body(ApiResponse.ok());
    }

    @PostMapping("/phone/otp/verify")
    public ApiResponse<Void> verifyPhoneOtp(@Valid @RequestBody PhoneOtpVerifyRequest req) {
        auth.confirmPhoneVerification(CurrentUser.id(), req.otp());
        return ApiResponse.ok();
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(HttpServletRequest http) {
        cookies.assertAllowedOrigin(http);
        String token = cookies.read(http)
                .orElseThrow(() -> new AppException(ErrorCode.REFRESH_TOKEN_INVALID, "No active session"));
        try {
            return withSession(HttpStatus.OK, auth.refresh(token, ClientInfo.from(http)));
        } catch (AppException e) {
            if (e.code() == ErrorCode.REFRESH_TOKEN_INVALID || e.code() == ErrorCode.REFRESH_TOKEN_REUSED) {
                // Drop the dead cookie so the browser stops sending it.
                return ResponseEntity.status(e.code().status())
                        .header(HttpHeaders.SET_COOKIE, cookies.clear())
                        .body(ApiError.of(e.code().name(), e.getMessage(), List.of(), MDC.get("requestId")));
            }
            throw e;
        }
    }

    /** Public on purpose: must work with an expired access token. Idempotent. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest http) {
        cookies.assertAllowedOrigin(http);
        cookies.read(http).ifPresent(auth::logout);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear()).build();
    }

    @PostMapping("/verify-email")
    public ApiResponse<Void> verifyEmail(@Valid @RequestBody TokenRequest req) {
        auth.verifyEmail(req.token());
        return ApiResponse.ok();
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<ApiResponse<Void>> resendVerification() {
        auth.resendVerificationEmail(CurrentUser.id());
        return ResponseEntity.accepted().body(ApiResponse.ok());
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        auth.forgotPassword(req);
        return ResponseEntity.accepted().body(ApiResponse.ok());
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        auth.resetPassword(req);
        return ApiResponse.ok();
    }

    private ResponseEntity<ApiResponse<AuthResponse>> withSession(HttpStatus status, AuthSession session) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookies.set(session.refreshToken(), session.refreshTtl()))
                .body(ApiResponse.ok(session.body()));
    }
}
