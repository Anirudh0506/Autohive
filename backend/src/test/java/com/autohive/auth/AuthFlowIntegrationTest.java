package com.autohive.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.support.IntegrationTestBase;
import com.autohive.support.TestSupportConfig;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class AuthFlowIntegrationTest extends IntegrationTestBase {

    // ---------- registration ----------

    @Test
    void registerCreatesCustomerAndStartsSession() throws Exception {
        String email = uniqueEmail();
        String phone = uniquePhone();
        mvc.perform(postJson("/api/v1/auth/register",
                        Map.of("email", email.toUpperCase(), "phone", phone, "password", PASSWORD, "fullName", "Asha Rao")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken", not(emptyString())))
                .andExpect(jsonPath("$.data.user.email").value(email))
                .andExpect(jsonPath("$.data.user.phone").value("+91" + phone))
                .andExpect(jsonPath("$.data.user.roles[0]").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.user.emailVerified").value(false))
                .andExpect(jsonPath("$.data.user.passwordHash").doesNotExist())
                .andExpect(cookie().httpOnly("ah_refresh", true))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/v1/auth")));
    }

    @Test
    void registerRejectsDuplicateEmailAndPhone() throws Exception {
        TestUser u = register();
        mvc.perform(postJson("/api/v1/auth/register",
                        Map.of("email", u.email(), "phone", uniquePhone(), "password", PASSWORD, "fullName", "Dup")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));
        mvc.perform(postJson("/api/v1/auth/register",
                        Map.of("email", uniqueEmail(), "phone", u.phone().substring(3), "password", PASSWORD, "fullName", "Dup")))
                .andExpect(status().isConflict());
    }

    @Test
    void registerValidatesInputWithFieldErrors() throws Exception {
        mvc.perform(postJson("/api/v1/auth/register",
                        Map.of("email", "not-an-email", "phone", "12345", "password", "weak", "fullName", "A")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details[?(@.field=='email')]").exists())
                .andExpect(jsonPath("$.error.details[?(@.field=='phone')]").exists())
                .andExpect(jsonPath("$.error.details[?(@.field=='password')]").exists())
                .andExpect(jsonPath("$.error.details[?(@.field=='fullName')]").exists());
    }

    // ---------- login ----------

    @Test
    void loginWorksWithEmailAndWithPhone() throws Exception {
        TestUser u = register();
        loginAs(u.email(), PASSWORD);
        loginAs(u.phone(), PASSWORD);
        loginAs(u.phone().substring(3), PASSWORD);
    }

    @Test
    void loginFailuresAreIndistinguishable() throws Exception {
        TestUser u = register();
        String wrongPw = mvc.perform(postJson("/api/v1/auth/login", Map.of("identifier", u.email(), "password", "Wrong-Pass1")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String noUser = mvc.perform(postJson("/api/v1/auth/login", Map.of("identifier", "nobody@test.autohive.local", "password", "Wrong-Pass1")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        assertThat(com.jayway.jsonpath.JsonPath.<String>read(wrongPw, "$.error.message"))
                .isEqualTo(com.jayway.jsonpath.JsonPath.<String>read(noUser, "$.error.message"));
        assertThat(com.jayway.jsonpath.JsonPath.<String>read(wrongPw, "$.error.code")).isEqualTo("INVALID_CREDENTIALS");
    }

    // ---------- access control ----------

    @Test
    void protectedEndpointsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer garbage.token.value"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotReachAdminApiButAdminCan() throws Exception {
        TestUser customer = register();
        mvc.perform(get("/api/v1/admin/users").header("Authorization", customer.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mvc.perform(get("/api/v1/admin/users").header("Authorization", admin().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.totalElements").isNumber());
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        TestUser u = register();
        String forged = u.accessToken().substring(0, u.accessToken().length() - 4) + "AAAA";
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + forged)).andExpect(status().isUnauthorized());
    }

    // ---------- refresh rotation ----------

    @Test
    void refreshRotatesTokenAndOldTokenIsDead() throws Exception {
        TestUser u = register();
        MvcResult r1 = mvc.perform(post("/api/v1/auth/refresh").cookie(u.refresh()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken", not(emptyString())))
                .andReturn();
        Cookie rotated = r1.getResponse().getCookie("ah_refresh");
        assertThat(rotated).isNotNull();
        assertThat(rotated.getValue()).isNotEqualTo(u.refresh().getValue());

        mvc.perform(post("/api/v1/auth/refresh").cookie(rotated)).andExpect(status().isOk());
    }

    @Test
    void reusingARotatedRefreshTokenRevokesTheWholeFamily() throws Exception {
        TestUser u = register();
        Cookie first = u.refresh();
        Cookie second = mvc.perform(post("/api/v1/auth/refresh").cookie(first)).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("ah_refresh");

        // Attacker (or buggy client) replays the first token.
        mvc.perform(post("/api/v1/auth/refresh").cookie(first))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("REFRESH_TOKEN_REUSED"))
                .andExpect(cookie().maxAge("ah_refresh", 0));

        // The legitimate newest token is now also dead.
        mvc.perform(post("/api/v1/auth/refresh").cookie(second))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("REFRESH_TOKEN_REUSED"));
    }

    @Test
    void refreshWithoutCookieOrWithUnknownTokenFails() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("ah_refresh", "unknown-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("REFRESH_TOKEN_INVALID"));
    }

    @Test
    void refreshFromDisallowedOriginIsRejected() throws Exception {
        TestUser u = register();
        mvc.perform(post("/api/v1/auth/refresh").cookie(u.refresh()).header("Origin", "https://evil.example"))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutRevokesRefreshToken() throws Exception {
        TestUser u = register();
        mvc.perform(post("/api/v1/auth/logout").cookie(u.refresh()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("ah_refresh", 0));
        mvc.perform(post("/api/v1/auth/refresh").cookie(u.refresh())).andExpect(status().isUnauthorized());
        // Logout stays idempotent.
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isNoContent());
    }

    // ---------- email verification ----------

    @Test
    void emailVerificationTokenIsSingleUse() throws Exception {
        TestUser u = register();
        String token = TestSupportConfig.tokenFromLatestMail(u.email(), "/verify-email?token=");

        mvc.perform(get("/api/v1/users/me").header("Authorization", u.bearer()))
                .andExpect(jsonPath("$.data.emailVerified").value(false));
        mvc.perform(postJson("/api/v1/auth/verify-email", Map.of("token", token))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/users/me").header("Authorization", u.bearer()))
                .andExpect(jsonPath("$.data.emailVerified").value(true));
        mvc.perform(postJson("/api/v1/auth/verify-email", Map.of("token", token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

    @Test
    void invalidEmailTokenIsRejected() throws Exception {
        mvc.perform(postJson("/api/v1/auth/verify-email", Map.of("token", "nope"))).andExpect(status().isBadRequest());
    }

    // ---------- password reset ----------

    @Test
    void forgotPasswordNeverRevealsWhetherAccountExists() throws Exception {
        mvc.perform(postJson("/api/v1/auth/forgot-password", Map.of("email", "ghost@test.autohive.local")))
                .andExpect(status().isAccepted());
    }

    @Test
    void passwordResetChangesPasswordAndEndsAllSessions() throws Exception {
        TestUser u = register();
        mvc.perform(postJson("/api/v1/auth/forgot-password", Map.of("email", u.email()))).andExpect(status().isAccepted());
        String token = TestSupportConfig.tokenFromLatestMail(u.email(), "/reset-password?token=");

        mvc.perform(postJson("/api/v1/auth/reset-password", Map.of("token", token, "newPassword", "weak")))
                .andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/auth/reset-password", Map.of("token", token, "newPassword", "Brand-New-Pass1")))
                .andExpect(status().isOk());

        mvc.perform(postJson("/api/v1/auth/reset-password", Map.of("token", token, "newPassword", "Another-Pass1")))
                .andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/auth/login", Map.of("identifier", u.email(), "password", PASSWORD)))
                .andExpect(status().isUnauthorized());
        loginAs(u.email(), "Brand-New-Pass1");
        mvc.perform(post("/api/v1/auth/refresh").cookie(u.refresh())).andExpect(status().isUnauthorized());
    }

    // ---------- OTP ----------

    @Test
    void phoneVerificationThenOtpLogin() throws Exception {
        TestUser u = register();

        // Unverified number: OTP login silently does nothing.
        mvc.perform(postJson("/api/v1/auth/otp/login/request", Map.of("phone", u.phone()))).andExpect(status().isAccepted());
        assertThat(TestSupportConfig.SMS.stream().anyMatch(s -> s.phone().equals(u.phone()))).isFalse();

        mvc.perform(post("/api/v1/auth/phone/otp/request")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/phone/otp/request").header("Authorization", u.bearer())).andExpect(status().isAccepted());
        String code = TestSupportConfig.latestOtp(u.phone());
        mvc.perform(postJson("/api/v1/auth/phone/otp/verify", Map.of("otp", wrong(code))).header("Authorization", u.bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_OTP"));
        mvc.perform(postJson("/api/v1/auth/phone/otp/verify", Map.of("otp", code)).header("Authorization", u.bearer()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/users/me").header("Authorization", u.bearer()))
                .andExpect(jsonPath("$.data.phoneVerified").value(true));

        mvc.perform(postJson("/api/v1/auth/otp/login/request", Map.of("phone", u.phone()))).andExpect(status().isAccepted());
        String loginCode = TestSupportConfig.latestOtp(u.phone());
        mvc.perform(postJson("/api/v1/auth/otp/login/verify", Map.of("phone", u.phone(), "otp", loginCode)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(u.email()))
                .andExpect(cookie().exists("ah_refresh"));
        // Single use
        mvc.perform(postJson("/api/v1/auth/otp/login/verify", Map.of("phone", u.phone(), "otp", loginCode)))
                .andExpect(status().isBadRequest());
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    // ---------- account status ----------

    @Test
    void suspendedUserCannotLoginOrRefreshAndReactivationRestoresAccess() throws Exception {
        TestUser u = register();
        TestUser admin = admin();

        mvc.perform(post("/api/v1/admin/users/" + u.id() + "/suspend").header("Authorization", admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mvc.perform(postJson("/api/v1/auth/login", Map.of("identifier", u.email(), "password", PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ACCOUNT_DISABLED"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(u.refresh())).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/admin/users/" + u.id() + "/reactivate").header("Authorization", admin.bearer()))
                .andExpect(status().isOk());
        loginAs(u.email(), PASSWORD);
    }
}
