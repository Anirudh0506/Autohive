package com.autohive.common.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** DEVELOPMENT ADAPTER: does not deliver email. Writes the message to the application log. */
@Slf4j
@Component
@ConditionalOnProperty(name = "autohive.mail.mode", havingValue = "log", matchIfMissing = true)
public class LoggingEmailSender implements EmailSender {

    @Override
    public void send(String to, String subject, String textBody) {
        log.info("[DEV-SIMULATED EMAIL, not delivered] to={} subject=\"{}\"\n{}", to, subject, textBody);
    }
}
