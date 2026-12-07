package com.autohive.common.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * DEVELOPMENT ADAPTER: does not send any SMS. The OTP is written to the application log so developers can complete
 * the flow locally. Disabled when {@code autohive.sms.mode} is anything other than {@code log} (e.g. in prod).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "autohive.sms.mode", havingValue = "log", matchIfMissing = true)
public class LoggingOtpSender implements OtpSender {

    @Override
    public void send(String phoneE164, String code, String purpose) {
        log.warn("[DEV-SIMULATED SMS, not sent] phone={} purpose={} otp={}", phoneE164, purpose, code);
    }
}
