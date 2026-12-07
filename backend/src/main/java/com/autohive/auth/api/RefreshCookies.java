package com.autohive.auth.api;

import com.autohive.common.exception.AppException;
import com.autohive.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Builds, reads and clears the HttpOnly refresh-token cookie, and checks the request Origin on cookie-bearing calls. */
@Component
public class RefreshCookies {

    static final String PATH = "/api/v1/auth";

    private final AppProperties props;

    public RefreshCookies(AppProperties props) {
        this.props = props;
    }

    public String set(String token, Duration ttl) {
        return base(token).maxAge(ttl).build().toString();
    }

    public String clear() {
        return base("").maxAge(Duration.ZERO).build().toString();
    }

    public Optional<String> read(HttpServletRequest req) {
        if (req.getCookies() == null) {
            return Optional.empty();
        }
        for (Cookie c : req.getCookies()) {
            if (c.getName().equals(props.refresh().cookieName()) && !c.getValue().isBlank()) {
                return Optional.of(c.getValue());
            }
        }
        return Optional.empty();
    }

    /** Defence in depth next to SameSite=Strict: reject browser requests whose Origin is not an allowed origin. */
    public void assertAllowedOrigin(HttpServletRequest req) {
        String origin = req.getHeader(HttpHeaders.ORIGIN);
        if (origin != null && !props.cors().allowedOrigins().contains(origin)) {
            throw AppException.forbidden("Origin not allowed");
        }
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(props.refresh().cookieName(), value)
                .httpOnly(true)
                .secure(props.refresh().cookieSecure())
                .sameSite(props.refresh().sameSite())
                .path(PATH);
    }
}
