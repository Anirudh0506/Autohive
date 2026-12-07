package com.autohive.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.common.storage.StorageService;
import com.autohive.support.IntegrationTestBase;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class UserFlowIntegrationTest extends IntegrationTestBase {

    @Test
    void profileCanBeReadAndUpdatedWithValidation() throws Exception {
        TestUser u = register();
        mvc.perform(patch("/api/v1/users/me").header("Authorization", u.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("fullName", "Asha Rao", "city", "Hyderabad", "dateOfBirth", "1992-04-12"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Asha Rao"))
                .andExpect(jsonPath("$.data.city").value("Hyderabad"));
        mvc.perform(get("/api/v1/users/me").header("Authorization", u.bearer()))
                .andExpect(jsonPath("$.data.city").value("Hyderabad"));

        mvc.perform(patch("/api/v1/users/me").header("Authorization", u.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("fullName", "", "dateOfBirth", "2999-01-01"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }

    @Test
    void becomingSellerGrantsRoleImmediately() throws Exception {
        TestUser u = register();
        mvc.perform(post("/api/v1/users/me/roles/seller").header("Authorization", u.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[1]").value("SELLER"));
    }

    @Test
    void dealerApplicationNeedsAdminApprovalBeforeRoleIsGranted() throws Exception {
        TestUser u = register();
        var application = Map.of("businessName", "Sharma Motors", "gstin", "36ABCDE1234F1Z5");

        mvc.perform(postJson("/api/v1/users/me/roles/dealer", application).header("Authorization", u.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dealerStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.roles[?(@=='DEALER')]").isEmpty());
        mvc.perform(postJson("/api/v1/users/me/roles/dealer", application).header("Authorization", u.bearer()))
                .andExpect(status().isConflict());

        // A normal user cannot approve themselves.
        mvc.perform(post("/api/v1/admin/users/" + u.id() + "/applications/DEALER/approve").header("Authorization", u.bearer()))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/admin/users/" + u.id() + "/applications/DEALER/approve").header("Authorization", admin().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dealerStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.data.roles[?(@=='DEALER')]").isNotEmpty());
    }

    @Test
    void invalidGstinIsRejected() throws Exception {
        TestUser u = register();
        mvc.perform(postJson("/api/v1/users/me/roles/rental-partner", Map.of("businessName", "Hive Rentals", "gstin", "BADGSTIN"))
                        .header("Authorization", u.bearer()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminCanGrantAndRevokeRolesButNotOnThemselves() throws Exception {
        TestUser u = register();
        TestUser admin = admin();
        mvc.perform(post("/api/v1/admin/users/" + u.id() + "/roles/RENTAL_PARTNER").header("Authorization", admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[?(@=='RENTAL_PARTNER')]").isNotEmpty());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/admin/users/" + u.id() + "/roles/RENTAL_PARTNER")
                        .header("Authorization", admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[?(@=='RENTAL_PARTNER')]").isEmpty());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/admin/users/" + u.id() + "/roles/CUSTOMER")
                        .header("Authorization", admin.bearer()))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/admin/users/" + admin.id() + "/suspend").header("Authorization", admin.bearer()))
                .andExpect(status().isConflict());
    }

    @Test
    void adminSearchFiltersByTextAndRole() throws Exception {
        TestUser u = register();
        mvc.perform(get("/api/v1/admin/users").param("q", u.email()).header("Authorization", admin().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].email").value(u.email()));
        mvc.perform(get("/api/v1/admin/users").param("role", "ADMIN").header("Authorization", admin().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].roles[?(@=='ADMIN')]").isNotEmpty());
    }

    @Test
    void changePasswordRequiresCurrentPasswordAndEndsOtherSessions() throws Exception {
        TestUser u = register();
        mvc.perform(postJson("/api/v1/users/me/password", Map.of("currentPassword", "Wrong-Pass1", "newPassword", "Fresh-Pass-123"))
                        .header("Authorization", u.bearer()))
                .andExpect(status().isUnauthorized());
        mvc.perform(postJson("/api/v1/users/me/password", Map.of("currentPassword", PASSWORD, "newPassword", "Fresh-Pass-123"))
                        .header("Authorization", u.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/refresh").cookie(u.refresh())).andExpect(status().isUnauthorized());
        loginAs(u.email(), "Fresh-Pass-123");
    }

    @Test
    void deactivationRequiresPasswordAndBlocksFutureLogin() throws Exception {
        TestUser u = register();
        mvc.perform(postJson("/api/v1/users/me/deactivate", Map.of("password", "Wrong-Pass1")).header("Authorization", u.bearer()))
                .andExpect(status().isUnauthorized());
        mvc.perform(postJson("/api/v1/users/me/deactivate", Map.of("password", PASSWORD)).header("Authorization", u.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(postJson("/api/v1/auth/login", Map.of("identifier", u.email(), "password", PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ACCOUNT_DISABLED"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(u.refresh())).andExpect(status().isUnauthorized());
    }

    // ---------- profile photo ----------

    @Test
    void photoUploadUrlOnlyAllowsImagesWithinSizeLimit() throws Exception {
        TestUser u = register();
        when(storage.presignUpload(any(), any(), any(), anyLong()))
                .thenAnswer(inv -> new StorageService.PresignedUpload("http://storage.test/put", inv.getArgument(1), inv.getArgument(2), inv.getArgument(3), 600));

        mvc.perform(postJson("/api/v1/users/me/photo/upload-url", Map.of("contentType", "image/png", "sizeBytes", 1000))
                        .header("Authorization", u.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.key").value(org.hamcrest.Matchers.startsWith("users/" + u.id() + "/avatar/")));
        mvc.perform(postJson("/api/v1/users/me/photo/upload-url", Map.of("contentType", "application/pdf", "sizeBytes", 1000))
                        .header("Authorization", u.bearer()))
                .andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/users/me/photo/upload-url", Map.of("contentType", "image/png", "sizeBytes", 50_000_000))
                        .header("Authorization", u.bearer()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void photoConfirmRejectsForeignKeysAndNonImageContent() throws Exception {
        TestUser u = register();
        TestUser other = register();

        mvc.perform(postJson("/api/v1/users/me/photo/confirm", Map.of("key", "users/" + other.id() + "/avatar/x.png"))
                        .header("Authorization", u.bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(postJson("/api/v1/users/me/photo/confirm", Map.of("key", "users/" + u.id() + "/avatar/../../secret.png"))
                        .header("Authorization", u.bearer()))
                .andExpect(status().isForbidden());

        String ownKey = "users/" + u.id() + "/avatar/fake.png";
        when(storage.stat(eq(StorageService.Bucket.PUBLIC), eq(ownKey))).thenReturn(Optional.of(new StorageService.ObjectInfo(100, "image/png")));
        when(storage.readPrefix(eq(StorageService.Bucket.PUBLIC), eq(ownKey), any(Integer.class))).thenReturn("<html>not an image".getBytes());
        mvc.perform(postJson("/api/v1/users/me/photo/confirm", Map.of("key", ownKey)).header("Authorization", u.bearer()))
                .andExpect(status().isUnprocessableEntity());
        verify(storage).delete(StorageService.Bucket.PUBLIC, ownKey);
    }

    @Test
    void photoConfirmAcceptsRealImageSignature() throws Exception {
        TestUser u = register();
        String key = "users/" + u.id() + "/avatar/ok.png";
        when(storage.stat(eq(StorageService.Bucket.PUBLIC), eq(key))).thenReturn(Optional.of(new StorageService.ObjectInfo(100, "image/png")));
        when(storage.readPrefix(eq(StorageService.Bucket.PUBLIC), eq(key), any(Integer.class)))
                .thenReturn(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0});
        when(storage.publicUrl(key)).thenReturn("http://cdn.test/" + key);

        mvc.perform(postJson("/api/v1/users/me/photo/confirm", Map.of("key", key)).header("Authorization", u.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.photoUrl").value("http://cdn.test/" + key));
        verify(storage, never()).delete(StorageService.Bucket.PUBLIC, key);
        assertThat(key).isNotBlank();
    }

    // ---------- public config ----------

    @Test
    void businessRulesArePublicAndCarryTheDisclaimer() throws Exception {
        mvc.perform(get("/api/v1/config/business-rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rental.gstRatePercent").value(18))
                .andExpect(jsonPath("$.data.rental.bookingHoldMinutes").value(10))
                .andExpect(jsonPath("$.data.rental.cancellationTiers[0].minHoursBeforePickup").value(48))
                .andExpect(jsonPath("$.data.resale.purchasePaymentsEnabled").value(false))
                .andExpect(jsonPath("$.data.disclaimer").value(org.hamcrest.Matchers.containsString("legal validation")));
    }
}
