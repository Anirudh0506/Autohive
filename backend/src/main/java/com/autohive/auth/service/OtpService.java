package com.autohive.auth.service;

import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.ratelimit.RateLimiter;
import com.autohive.common.sms.OtpSender;
import com.autohive.common.util.Tokens;
import com.autohive.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/** Generates, delivers and checks one-time passcodes. Codes are single-use, expire, and lock after too many tries. */
@Service
public class OtpService {

    public enum Purpose { LOGIN, VERIFY_PHONE }

    private final OtpStore store;
    private final OtpSender sender;
    private final RateLimiter rateLimiter;
    private final AppProperties props;

    public OtpService(OtpStore store, OtpSender sender, RateLimiter rateLimiter, AppProperties props) {
        this.store = store;
        this.sender = sender;
        this.rateLimiter = rateLimiter;
        this.props = props;
    }

    /** Throws RATE_LIMITED when the per-phone request budget is exhausted. */
    public void issue(Purpose purpose, String phone) {
        var otp = props.otp();
        if (!rateLimiter.tryAcquire("otp:" + purpose + ":" + phone, otp.requestsPerWindow(), otp.requestWindow())) {
            throw new AppException(ErrorCode.RATE_LIMITED, "Too many OTP requests. Please try again later.");
        }
        String code = Tokens.numericCode(otp.length());
        store.put(key(purpose, phone), hash(purpose, phone, code), otp.ttl());
        sender.send(phone, code, purpose.name());
    }

    /** Consumes the OTP on success. Throws INVALID_OTP on wrong/expired/locked-out codes. */
    public void verify(Purpose purpose, String phone, String code) {
        String key = key(purpose, phone);
        var entry = store.get(key).orElseThrow(this::invalid);
        if (entry.attempts() >= props.otp().maxAttempts()) {
            store.delete(key);
            throw invalid();
        }
        byte[] expected = entry.hash().getBytes(StandardCharsets.UTF_8);
        byte[] actual = hash(purpose, phone, code).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, actual)) {
            store.incrementAttempts(key);
            throw invalid();
        }
        store.delete(key);
    }

    private AppException invalid() {
        return new AppException(ErrorCode.INVALID_OTP, "The code is incorrect or has expired.");
    }

    private static String key(Purpose purpose, String phone) {
        return purpose + ":" + phone;
    }

    /** Keyed hash so a leaked store cannot be brute-forced offline without the server secret. */
    private String hash(Purpose purpose, String phone, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.jwt().secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((purpose + "|" + phone + "|" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }
}
