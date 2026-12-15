package com.autohive.common.ratelimit;

import com.autohive.common.api.ApiError;
import com.autohive.common.exception.ErrorCode;
import com.autohive.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Per-client-IP limit on the unauthenticated auth endpoints (login, register, OTP, reset). Refresh and logout are exempt. */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiter limiter;
    private final AppProperties props;
    private final ObjectMapper mapper;

    public RateLimitFilter(RateLimiter limiter, AppProperties props, ObjectMapper mapper) {
        this.limiter = limiter;
        this.props = props;
        this.mapper = mapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !props.rateLimit().enabled()
                || !"POST".equals(request.getMethod())
                || !request.getRequestURI().startsWith("/api/v1/auth/")
                // Refresh and logout need a valid token and run on every page load, so they must not share the
                // brute-force bucket with login, register and OTP.
                || request.getRequestURI().equals("/api/v1/auth/refresh")
                || request.getRequestURI().equals("/api/v1/auth/logout");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String key = "auth:" + req.getRemoteAddr();
        if (!limiter.tryAcquire(key, props.rateLimit().authPerMinute(), Duration.ofMinutes(1))) {
            res.setStatus(429);
            res.setHeader("Retry-After", "60");
            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
            mapper.writeValue(
                    res.getOutputStream(),
                    ApiError.of(ErrorCode.RATE_LIMITED.name(), "Too many requests. Please slow down.", List.of(), MDC.get("requestId")));
            return;
        }
        chain.doFilter(req, res);
    }
}
