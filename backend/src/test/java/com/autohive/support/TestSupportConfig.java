package com.autohive.support;

import com.autohive.common.mail.EmailSender;
import com.autohive.common.sms.OtpSender;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Captures outbound email/SMS so tests can follow verification links and OTPs without any real delivery. */
@TestConfiguration
public class TestSupportConfig {

    public record Mail(String to, String subject, String body) {}

    public record Sms(String phone, String code, String purpose) {}

    public static final List<Mail> MAILS = new CopyOnWriteArrayList<>();
    public static final List<Sms> SMS = new CopyOnWriteArrayList<>();

    @Bean
    @Primary
    EmailSender capturingEmailSender() {
        return (to, subject, body) -> MAILS.add(new Mail(to, subject, body));
    }

    @Bean
    @Primary
    OtpSender capturingOtpSender() {
        return (phone, code, purpose) -> SMS.add(new Sms(phone, code, purpose));
    }

    public static String tokenFromLatestMail(String to, String paramMarker) {
        for (int i = MAILS.size() - 1; i >= 0; i--) {
            Mail m = MAILS.get(i);
            if (m.to().equals(to) && m.body().contains(paramMarker)) {
                String body = m.body();
                int start = body.indexOf(paramMarker) + paramMarker.length();
                int end = start;
                while (end < body.length() && !Character.isWhitespace(body.charAt(end))) {
                    end++;
                }
                return body.substring(start, end);
            }
        }
        throw new AssertionError("No mail with " + paramMarker + " sent to " + to);
    }

    public static String latestOtp(String phone) {
        for (int i = SMS.size() - 1; i >= 0; i--) {
            if (SMS.get(i).phone().equals(phone)) {
                return SMS.get(i).code();
            }
        }
        throw new AssertionError("No OTP sent to " + phone);
    }
}
