package com.autohive.common.sms;

/** Outbound OTP SMS port. No production implementation exists yet. */
public interface OtpSender {
    void send(String phoneE164, String code, String purpose);
}
