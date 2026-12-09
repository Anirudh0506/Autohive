package com.autohive.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Typed configuration for everything under the {@code autohive.*} prefix (except storage and business rules). */
@Validated
@ConfigurationProperties(prefix = "autohive")
public record AppProperties(
        @NotBlank @DefaultValue("http://localhost:5173") String frontendBaseUrl,
        @DefaultValue Cors cors,
        @DefaultValue Jwt jwt,
        @DefaultValue Refresh refresh,
        @DefaultValue Passwords passwords,
        @DefaultValue Tokens tokens,
        @DefaultValue Otp otp,
        @DefaultValue RateLimit rateLimit,
        @DefaultValue Redis redis,
        @DefaultValue Mail mail,
        @DefaultValue Sms sms,
        @DefaultValue Bootstrap bootstrap,
        @DefaultValue Crypto crypto,
        @DefaultValue Scheduling scheduling,
        @DefaultValue Payments payments) {

    public record Cors(@DefaultValue("http://localhost:5173") List<String> allowedOrigins) {}

    public record Jwt(String secret, @DefaultValue("autohive") String issuer, @DefaultValue("PT15M") Duration accessTtl) {}

    public record Refresh(
            @DefaultValue("P7D") Duration ttl,
            @DefaultValue("ah_refresh") String cookieName,
            @DefaultValue("false") boolean cookieSecure,
            @DefaultValue("Strict") String sameSite) {}

    public record Passwords(@Min(4) @DefaultValue("12") int bcryptStrength) {}

    public record Tokens(
            @DefaultValue("PT24H") Duration emailVerificationTtl, @DefaultValue("PT1H") Duration passwordResetTtl) {}

    public record Otp(
            @DefaultValue("6") int length,
            @DefaultValue("PT5M") Duration ttl,
            @DefaultValue("5") int maxAttempts,
            @DefaultValue("3") int requestsPerWindow,
            @DefaultValue("PT10M") Duration requestWindow) {}

    public record RateLimit(@DefaultValue("true") boolean enabled, @DefaultValue("10") int authPerMinute) {}

    public record Redis(@DefaultValue("true") boolean enabled) {}

    public record Mail(@DefaultValue("log") String mode, @DefaultValue("no-reply@autohive.local") String from) {}

    public record Crypto(String dataKey) {}

    public record Scheduling(@DefaultValue("true") boolean enabled) {}

    public record Payments(@DefaultValue("dev") String gateway) {}

    public record Sms(@DefaultValue("log") String mode) {}

    public record Bootstrap(String adminEmail, String adminPhone, String adminPassword) {
        public boolean enabled() {
            return notBlank(adminEmail) && notBlank(adminPhone) && notBlank(adminPassword);
        }

        private static boolean notBlank(String s) {
            return s != null && !s.isBlank();
        }
    }
}
