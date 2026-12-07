package com.autohive.common.mail;

/** Outbound email port. Implementations: {@link LoggingEmailSender} (dev, simulated) and {@link SmtpEmailSender}. */
public interface EmailSender {
    void send(String to, String subject, String textBody);
}
