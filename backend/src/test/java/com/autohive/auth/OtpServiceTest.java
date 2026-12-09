package com.autohive.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.autohive.auth.service.InMemoryOtpStore;
import com.autohive.auth.service.OtpService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.ratelimit.InMemoryRateLimiter;
import com.autohive.config.AppProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OtpServiceTest {

    private static final String PHONE = "+919876543210";

    private final List<String> sent = new ArrayList<>();
    private MutableClock clock;
    private OtpService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2025-01-01T10:00:00Z"));
        var props = new AppProperties(
                null,
                null,
                new AppProperties.Jwt("unit-test-secret-0123456789-0123456789", "autohive", Duration.ofMinutes(15)),
                null,
                null,
                null,
                new AppProperties.Otp(6, Duration.ofMinutes(5), 3, 3, Duration.ofMinutes(10)),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
        service = new OtpService(
                new InMemoryOtpStore(clock), (phone, code, purpose) -> sent.add(code), new InMemoryRateLimiter(clock), props);
    }

    @Test
    void correctCodeVerifiesOnceOnly() {
        service.issue(OtpService.Purpose.LOGIN, PHONE);
        String code = sent.get(0);
        assertThat(code).hasSize(6).containsOnlyDigits();

        service.verify(OtpService.Purpose.LOGIN, PHONE, code);
        assertThatThrownBy(() -> service.verify(OtpService.Purpose.LOGIN, PHONE, code))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).code())
                .isEqualTo(ErrorCode.INVALID_OTP);
    }

    @Test
    void codeFromOnePurposeCannotBeUsedForAnother() {
        service.issue(OtpService.Purpose.LOGIN, PHONE);
        assertThatThrownBy(() -> service.verify(OtpService.Purpose.VERIFY_PHONE, PHONE, sent.get(0)))
                .isInstanceOf(AppException.class);
    }

    @Test
    void locksOutAfterMaxWrongAttemptsEvenForCorrectCode() {
        service.issue(OtpService.Purpose.LOGIN, PHONE);
        String correct = sent.get(0);
        String wrong = correct.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> service.verify(OtpService.Purpose.LOGIN, PHONE, wrong)).isInstanceOf(AppException.class);
        }
        assertThatThrownBy(() -> service.verify(OtpService.Purpose.LOGIN, PHONE, correct)).isInstanceOf(AppException.class);
    }

    @Test
    void expiredCodeIsRejected() {
        service.issue(OtpService.Purpose.LOGIN, PHONE);
        clock.advance(Duration.ofMinutes(6));
        assertThatThrownBy(() -> service.verify(OtpService.Purpose.LOGIN, PHONE, sent.get(0))).isInstanceOf(AppException.class);
    }

    @Test
    void requestsAreRateLimitedPerPhone() {
        for (int i = 0; i < 3; i++) {
            service.issue(OtpService.Purpose.LOGIN, PHONE);
        }
        assertThatThrownBy(() -> service.issue(OtpService.Purpose.LOGIN, PHONE))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).code())
                .isEqualTo(ErrorCode.RATE_LIMITED);
        // A different phone is unaffected.
        service.issue(OtpService.Purpose.LOGIN, "+919876500000");
        // The window resets.
        clock.advance(Duration.ofMinutes(11));
        service.issue(OtpService.Purpose.LOGIN, PHONE);
    }

    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
