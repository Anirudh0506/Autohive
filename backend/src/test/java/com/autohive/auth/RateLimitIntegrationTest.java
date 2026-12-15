package com.autohive.auth;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.support.IntegrationTestBase;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "autohive.rate-limit.auth-per-minute=3")
class RateLimitIntegrationTest extends IntegrationTestBase {

    @Test
    void fourthAuthRequestWithinAMinuteIsRejected() throws Exception {
        var body = Map.of("identifier", "nobody@test.autohive.local", "password", "Whatever1");
        for (int i = 0; i < 3; i++) {
            mvc.perform(postJson("/api/v1/auth/login", body)).andExpect(status().isUnauthorized());
        }
        mvc.perform(postJson("/api/v1/auth/login", body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
    }

    @Test
    void refreshIsNotCountedAgainstTheLoginBucket() throws Exception {
        for (int i = 0; i < 8; i++) {
            // No cookie: rejected as unauthenticated, but never rate limited.
            mvc.perform(postJson("/api/v1/auth/refresh", Map.of())).andExpect(status().is(org.hamcrest.Matchers.not(429)));
        }
    }
}
