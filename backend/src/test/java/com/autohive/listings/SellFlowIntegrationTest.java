package com.autohive.listings;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.common.storage.StorageService;
import com.autohive.support.Fixtures;
import com.autohive.support.IntegrationTestBase;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class SellFlowIntegrationTest extends IntegrationTestBase {

    UUID variant;
    TestUser seller;
    TestUser admin;
    int plate = (int) (System.nanoTime() % 1000);

    @BeforeEach
    void setUp() throws Exception {
        variant = Fixtures.variantId(jdbc, "creta", "SX Petrol MT");
        seller = newSeller();
        admin = admin();
        when(storage.presignUpload(any(), any(), any(), anyLong())).thenAnswer(inv ->
                new StorageService.PresignedUpload("http://storage.test/put/" + inv.getArgument(1), inv.getArgument(1), inv.getArgument(2), inv.getArgument(3), 600));
        when(storage.stat(any(), any())).thenReturn(Optional.of(new StorageService.ObjectInfo(1000, "image/png")));
        when(storage.readPrefix(any(), any(), any(Integer.class))).thenReturn(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0});
        when(storage.publicUrl(any())).thenAnswer(inv -> "http://cdn.test/" + inv.getArgument(0));
    }

    TestUser newSeller() throws Exception {
        TestUser u = register();
        mvc.perform(post("/api/v1/users/me/roles/seller").header("Authorization", u.bearer())).andExpect(status().isOk());
        return loginAs(u.email(), PASSWORD); // new token carries the SELLER role
    }

    Map<String, Object> body(String city, long price) {
        Map<String, Object> b = new HashMap<>();
        b.put("variantId", variant.toString());
        b.put("registrationNumber", "TS09" + (char) ('A' + java.util.concurrent.ThreadLocalRandom.current().nextInt(26)) + "Q" + String.format("%04d", java.util.concurrent.ThreadLocalRandom.current().nextInt(10000)));
        b.put("manufactureYear", 2021);
        b.put("registrationYear", 2021);
        b.put("kmDriven", 29000);
        b.put("ownersCount", 1);
        b.put("colour", "Phantom Black");
        b.put("city", city);
        b.put("locality", "Madhapur");
        b.put("askingPrice", price);
        b.put("description", "Single owner, regularly serviced.");
        b.put("facts", Map.of("ACCIDENT_DISCLOSURE", "No accident declared", "INSURANCE", "Comprehensive until March"));
        return b;
    }

    String createDraft(TestUser u, String city, long price) throws Exception {
        String res = mvc.perform(postJson("/api/v1/seller/listings", body(city, price)).header("Authorization", u.bearer()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.data.summary.id");
    }

    void addPhotos(TestUser u, String id, int n) throws Exception {
        List<Map<String, Object>> files = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            files.add(Map.of("contentType", "image/png", "sizeBytes", 1000));
        }
        String slots = mvc.perform(postJson("/api/v1/seller/listings/" + id + "/images/upload-urls", Map.of("files", files)).header("Authorization", u.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> confirm = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            confirm.add(Map.of("key", JsonPath.<String>read(slots, "$.data[" + i + "].key"), "kind", i == n - 1 && n > 3 ? "INTERIOR" : "EXTERIOR"));
        }
        mvc.perform(postJson("/api/v1/seller/listings/" + id + "/images/confirm", Map.of("images", confirm)).header("Authorization", u.bearer()))
                .andExpect(status().isOk());
    }

    MockHttpServletRequestBuilder act(String path, TestUser u) {
        return post(path).header("Authorization", u.bearer());
    }

    String activeListing(TestUser u, String city, long price) throws Exception {
        String id = createDraft(u, city, price);
        addPhotos(u, id, 3);
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", u)).andExpect(status().isOk());
        mvc.perform(act("/api/v1/admin/listings/" + id + "/approve", admin)).andExpect(status().isOk());
        return id;
    }

    // ------------------------------------------------------------------ creation and validation

    @Test
    void onlySellersAndDealersCanUseSellerApis() throws Exception {
        TestUser customer = register();
        mvc.perform(get("/api/v1/seller/listings").header("Authorization", customer.bearer())).andExpect(status().isForbidden());
        mvc.perform(postJson("/api/v1/seller/listings", body("Pune", 500000)).header("Authorization", customer.bearer())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/seller/listings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/seller/listings").header("Authorization", seller.bearer())).andExpect(status().isOk());
    }

    @Test
    void createsADraftThatIsInvisibleToBuyersAndStoresSellerProvidedFacts() throws Exception {
        String city = Fixtures.uniqueCity();
        String id = createDraft(seller, city, 1290000);
        mvc.perform(get("/api/v1/seller/listings/" + id).header("Authorization", seller.bearer()))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.summary.title").value(containsString("Hyundai Creta SX Petrol MT")))
                .andExpect(jsonPath("$.data.registrationNumber").value(org.hamcrest.Matchers.startsWith("TS09")))
                .andExpect(jsonPath("$.data.trust[?(@.key=='ACCIDENT_DISCLOSURE')].provenance").value("SELLER_PROVIDED"))
                .andExpect(jsonPath("$.data.trust[?(@.key=='OWNER_COUNT')].provenance").value("SELLER_PROVIDED"))
                .andExpect(jsonPath("$.data.trust[?(@.key=='PUC')].provenance").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.data.trust[?(@.provenance=='VERIFIED')]").isEmpty());
        mvc.perform(get("/api/v1/listings").param("city", city)).andExpect(jsonPath("$.meta.totalElements").value(0));
        mvc.perform(get("/api/v1/listings/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void validatesTheListingRequest() throws Exception {
        Map<String, Object> bad = body("Pune", 5000);
        bad.put("registrationNumber", "NOTAPLATE");
        bad.put("kmDriven", -5);
        bad.put("manufactureYear", 2099);
        mvc.perform(postJson("/api/v1/seller/listings", bad).header("Authorization", seller.bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[?(@.field=='registrationNumber')]").exists())
                .andExpect(jsonPath("$.error.details[?(@.field=='kmDriven')]").exists())
                .andExpect(jsonPath("$.error.details[?(@.field=='askingPrice')]").exists());

        Map<String, Object> yearOrder = body("Pune", 500000);
        yearOrder.put("registrationYear", 2019);
        mvc.perform(postJson("/api/v1/seller/listings", yearOrder).header("Authorization", seller.bearer()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].field").value("registrationYear"));

        Map<String, Object> unknownFact = body("Pune", 500000);
        unknownFact.put("facts", Map.of("REGISTRATION", "forged"));
        mvc.perform(postJson("/api/v1/seller/listings", unknownFact).header("Authorization", seller.bearer())).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateRegistrationNumbersEvenWithDifferentFormatting() throws Exception {
        Map<String, Object> first = body("Pune", 500000);
        String digits = String.format("%04d", ++plate % 10000);
        first.put("registrationNumber", "MH 12 AB " + digits);
        mvc.perform(postJson("/api/v1/seller/listings", first).header("Authorization", seller.bearer())).andExpect(status().isCreated());
        Map<String, Object> dup = new HashMap<>(first);
        dup.put("registrationNumber", "mh12ab" + digits);
        mvc.perform(postJson("/api/v1/seller/listings", dup).header("Authorization", newSeller().bearer())).andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ ownership

    @Test
    void sellersCannotSeeEditOrActOnEachOthersListings() throws Exception {
        String id = createDraft(seller, Fixtures.uniqueCity(), 700000);
        TestUser other = newSeller();
        mvc.perform(get("/api/v1/seller/listings/" + id).header("Authorization", other.bearer())).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/seller/listings/" + id).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body("Pune", 500000)))
                .header("Authorization", other.bearer())).andExpect(status().isNotFound());
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", other)).andExpect(status().isNotFound());
        mvc.perform(act("/api/v1/seller/listings/" + id + "/images/upload-urls", other).contentType(MediaType.APPLICATION_JSON)
                .content("{\"files\":[{\"contentType\":\"image/png\",\"sizeBytes\":10}]}")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/seller/listings").header("Authorization", other.bearer())).andExpect(jsonPath("$.data[?(@.summary.id=='" + id + "')]").isEmpty());
    }

    // ------------------------------------------------------------------ photos and submission

    @Test
    void cannotSubmitWithoutEnoughPhotos() throws Exception {
        String id = createDraft(seller, Fixtures.uniqueCity(), 700000);
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", seller))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].field").value("images"));
        addPhotos(seller, id, 2);
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", seller)).andExpect(status().isBadRequest());
        addPhotos(seller, id, 1);
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", seller)).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));
    }

    @Test
    void photoUploadsAreValidatedAndScopedToTheListing() throws Exception {
        String id = createDraft(seller, Fixtures.uniqueCity(), 700000);
        mvc.perform(postJson("/api/v1/seller/listings/" + id + "/images/upload-urls", Map.of("files", List.of(Map.of("contentType", "application/pdf", "sizeBytes", 10))))
                .header("Authorization", seller.bearer())).andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/seller/listings/" + id + "/images/confirm", Map.of("images", List.of(Map.of("key", "vehicles/" + UUID.randomUUID() + "/images/x.png"))))
                .header("Authorization", seller.bearer())).andExpect(status().isForbidden());

        // a non-image disguised as one is refused and removed from storage
        String slots = mvc.perform(postJson("/api/v1/seller/listings/" + id + "/images/upload-urls", Map.of("files", List.of(Map.of("contentType", "image/png", "sizeBytes", 10))))
                .header("Authorization", seller.bearer())).andReturn().getResponse().getContentAsString();
        String key = JsonPath.read(slots, "$.data[0].key");
        when(storage.readPrefix(any(), eq(key), any(Integer.class))).thenReturn("<script>alert(1)</script>".getBytes());
        mvc.perform(postJson("/api/v1/seller/listings/" + id + "/images/confirm", Map.of("images", List.of(Map.of("key", key)))).header("Authorization", seller.bearer()))
                .andExpect(status().isUnprocessableEntity());
        org.mockito.Mockito.verify(storage).delete(StorageService.Bucket.PUBLIC, key);
    }

    @Test
    void enforcesAtMostTwelvePhotosAndSupportsReorderAndDelete() throws Exception {
        String id = createDraft(seller, Fixtures.uniqueCity(), 700000);
        addPhotos(seller, id, 4);
        String res = mvc.perform(get("/api/v1/seller/listings/" + id).header("Authorization", seller.bearer())).andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(res, "$.data.images[*].id");
        assertThat(ids).hasSize(4);
        List<String> reversed = new ArrayList<>(ids);
        java.util.Collections.reverse(reversed);
        mvc.perform(put("/api/v1/seller/listings/" + id + "/images/order").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("imageIds", reversed))).header("Authorization", seller.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.images[0].id").value(reversed.get(0)));
        mvc.perform(put("/api/v1/seller/listings/" + id + "/images/order").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("imageIds", ids.subList(0, 2)))).header("Authorization", seller.bearer())).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/v1/seller/listings/" + id + "/images/" + reversed.get(0)).header("Authorization", seller.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.images", hasSize(3)));
        addPhotos(seller, id, 9);
        List<Map<String, Object>> files = new ArrayList<>();
        files.add(Map.of("contentType", "image/png", "sizeBytes", 10));
        mvc.perform(postJson("/api/v1/seller/listings/" + id + "/images/upload-urls", Map.of("files", files)).header("Authorization", seller.bearer())).andExpect(status().isBadRequest());
    }

    private static org.assertj.core.api.ListAssert<String> assertThat(List<String> l) {
        return org.assertj.core.api.Assertions.assertThat(l);
    }

    // ------------------------------------------------------------------ moderation and lifecycle

    @Test
    void listingGoesLiveOnlyAfterAdminApproval() throws Exception {
        String city = Fixtures.uniqueCity();
        String id = createDraft(seller, city, 1290000);
        addPhotos(seller, id, 3);
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", seller)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/listings").param("city", city)).andExpect(jsonPath("$.meta.totalElements").value(0));

        mvc.perform(get("/api/v1/admin/listings").header("Authorization", seller.bearer())).andExpect(status().isForbidden());
        mvc.perform(act("/api/v1/admin/listings/" + id + "/approve", seller)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/listings").header("Authorization", admin.bearer())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/listings/" + id).header("Authorization", admin.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.summary.id").value(id));

        mvc.perform(act("/api/v1/admin/listings/" + id + "/approve", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/listings").param("city", city)).andExpect(jsonPath("$.meta.totalElements").value(1));
        mvc.perform(get("/api/v1/listings/" + id)).andExpect(status().isOk());
        mvc.perform(act("/api/v1/admin/listings/" + id + "/approve", admin)).andExpect(status().isConflict()); // not pending any more
    }

    @Test
    void rejectionNeedsAReasonThatTheSellerCanReadAndFix() throws Exception {
        String id = createDraft(seller, Fixtures.uniqueCity(), 900000);
        addPhotos(seller, id, 3);
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", seller)).andExpect(status().isOk());
        mvc.perform(postJson("/api/v1/admin/listings/" + id + "/reject", Map.of("reason", "")).header("Authorization", admin.bearer())).andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/admin/listings/" + id + "/reject", Map.of("reason", "Photos are too dark to judge the condition.")).header("Authorization", admin.bearer()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/seller/listings/" + id).header("Authorization", seller.bearer()))
                .andExpect(jsonPath("$.data.status").value("REJECTED")).andExpect(jsonPath("$.data.rejectReason").value(containsString("too dark")));
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", seller)).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));
        mvc.perform(get("/api/v1/seller/listings/" + id).header("Authorization", seller.bearer())).andExpect(jsonPath("$.data.rejectReason").doesNotExist());
    }

    @Test
    void pauseResumeAndSoldFollowTheStateMachine() throws Exception {
        String city = Fixtures.uniqueCity();
        String id = activeListing(seller, city, 1200000);
        mvc.perform(act("/api/v1/seller/listings/" + id + "/resume", seller)).andExpect(status().isConflict()); // not paused
        mvc.perform(act("/api/v1/seller/listings/" + id + "/pause", seller)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/listings").param("city", city)).andExpect(jsonPath("$.meta.totalElements").value(0));
        mvc.perform(act("/api/v1/seller/listings/" + id + "/resume", seller)).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ACTIVE"));
        mvc.perform(act("/api/v1/seller/listings/" + id + "/mark-sold", seller)).andExpect(status().isOk());
        mvc.perform(act("/api/v1/seller/listings/" + id + "/pause", seller)).andExpect(status().isConflict());
        mvc.perform(act("/api/v1/seller/listings/" + id + "/submit", seller)).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/listings/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void editingPriceKeepsListingLiveButChangingTheCarSendsItBackToReview() throws Exception {
        String id = activeListing(seller, Fixtures.uniqueCity(), 1200000);
        Map<String, Object> priceOnly = body("Hyderabad", 1100000);
        String reg = JsonPath.read(mvc.perform(get("/api/v1/seller/listings/" + id).header("Authorization", seller.bearer())).andReturn().getResponse().getContentAsString(), "$.data.registrationNumber");
        priceOnly.put("registrationNumber", reg);
        mvc.perform(put("/api/v1/seller/listings/" + id).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(priceOnly)).header("Authorization", seller.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ACTIVE")).andExpect(jsonPath("$.data.summary.price").value(1100000));

        Map<String, Object> kmChanged = new HashMap<>(priceOnly);
        kmChanged.put("kmDriven", 5000);
        mvc.perform(put("/api/v1/seller/listings/" + id).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(kmChanged)).header("Authorization", seller.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));
        mvc.perform(get("/api/v1/listings/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void sellerDashboardCountsListingsAndInbox() throws Exception {
        TestUser s = newSeller();
        activeListing(s, Fixtures.uniqueCity(), 800000);
        createDraft(s, Fixtures.uniqueCity(), 800000);
        mvc.perform(get("/api/v1/seller/dashboard").header("Authorization", s.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.active").value(1)).andExpect(jsonPath("$.data.drafts").value(1))
                .andExpect(jsonPath("$.data.newEnquiries").value(0));
    }
}
