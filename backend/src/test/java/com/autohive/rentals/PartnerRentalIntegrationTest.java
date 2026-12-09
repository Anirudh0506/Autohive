package com.autohive.rentals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.support.Fixtures;
import com.autohive.support.RentalTestBase;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class PartnerRentalIntegrationTest extends RentalTestBase {

    private int seq = (int) (System.nanoTime() % 5000);

    private Map<String, Object> body(String rentCity) {
        Map<String, Object> b = new HashMap<>();
        b.put("variantId", Fixtures.variantId(jdbc, "creta", "SX Petrol MT").toString());
        b.put("registrationNumber", "TS09" + (char) ('A' + java.util.concurrent.ThreadLocalRandom.current().nextInt(26)) + "R" + String.format("%04d", ++seq % 10000));
        b.put("manufactureYear", 2022);
        b.put("kmDriven", 12000);
        b.put("colour", "Black");
        b.put("city", rentCity);
        b.put("dailyPrice", 2800);
        b.put("hourlyPrice", 220);
        b.put("weeklyDiscountPct", 10);
        b.put("securityDeposit", 8000);
        b.put("kmAllowancePerDay", 300);
        b.put("excessKmRate", 12);
        b.put("fuelPolicy", "Return with the same fuel level");
        b.put("minDurationHours", 4);
        b.put("maxDurationDays", 30);
        b.put("minNoticeHours", 2);
        b.put("bookingMode", "INSTANT");
        b.put("insuranceInfo", "Comprehensive insurance included");
        b.put("locations", List.of(Map.of("name", "Airport car park", "address", "Terminal 1", "pickup", true, "dropoff", true)));
        return b;
    }

    private String createListing(TestUser p, String rentCity) throws Exception {
        String res = mvc.perform(postJson("/api/v1/partner/rentals", body(rentCity)).header("Authorization", p.bearer())).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.data.summary.id");
    }

    private void addPhotos(TestUser p, String id, int n) throws Exception {
        List<Map<String, Object>> files = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            files.add(Map.of("contentType", "image/png", "sizeBytes", 1000));
        }
        String slots = mvc.perform(postJson("/api/v1/partner/rentals/" + id + "/images/upload-urls", Map.of("files", files)).header("Authorization", p.bearer())).andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> confirm = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            confirm.add(Map.of("key", JsonPath.<String>read(slots, "$.data[" + i + "].key")));
        }
        mvc.perform(postJson("/api/v1/partner/rentals/" + id + "/images/confirm", Map.of("images", confirm)).header("Authorization", p.bearer())).andExpect(status().isOk());
    }

    private void addRc(TestUser p, String id) throws Exception {
        String slot = mvc.perform(postJson("/api/v1/partner/rentals/" + id + "/documents/upload-url", Map.of("type", "RC", "contentType", "application/pdf", "sizeBytes", 5000)).header("Authorization", p.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String key = JsonPath.read(slot, "$.data.key");
        org.mockito.Mockito.when(storage.readPrefix(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(key), org.mockito.ArgumentMatchers.any(Integer.class)))
                .thenReturn("%PDF-1.7 ....".getBytes());
        mvc.perform(postJson("/api/v1/partner/rentals/" + id + "/documents/confirm", Map.of("key", key, "type", "RC")).header("Authorization", p.bearer())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.documents[0].type").value("RC")).andExpect(jsonPath("$.data.documents[0].status").value("UPLOADED"));
    }

    @Test
    void onlyRentalPartnersCanUsePartnerApis() throws Exception {
        TestUser customer = register();
        mvc.perform(get("/api/v1/partner/rentals").header("Authorization", customer.bearer())).andExpect(status().isForbidden());
        mvc.perform(postJson("/api/v1/partner/rentals", body("Pune")).header("Authorization", customer.bearer())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/partner/rentals")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/partner/rentals").header("Authorization", partner.bearer())).andExpect(status().isOk());
    }

    @Test
    void listingGoesLiveOnlyAfterPhotosOwnershipDocumentAndAdminVerification() throws Exception {
        String rentCity = Fixtures.uniqueCity();
        String id = createListing(partner, rentCity);
        mvc.perform(get("/api/v1/partner/rentals/" + id).header("Authorization", partner.bearer())).andExpect(jsonPath("$.data.status").value("DRAFT"));

        mvc.perform(post("/api/v1/partner/rentals/" + id + "/submit").header("Authorization", partner.bearer()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[?(@.field=='images')]").exists()).andExpect(jsonPath("$.error.details[?(@.field=='documents')]").exists());
        addPhotos(partner, id, 3);
        addRc(partner, id);
        mvc.perform(post("/api/v1/partner/rentals/" + id + "/submit").header("Authorization", partner.bearer())).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING_VERIFICATION"));
        mvc.perform(get("/api/v1/rentals").param("city", rentCity)).andExpect(jsonPath("$.meta.totalElements").value(0));          // not visible yet
        mvc.perform(put("/api/v1/partner/rentals/" + id).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body(rentCity))).header("Authorization", partner.bearer()))
                .andExpect(status().isConflict());                                                                                    // locked while in review

        mvc.perform(get("/api/v1/admin/rentals").header("Authorization", partner.bearer())).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/rentals/" + id + "/approve").header("Authorization", partner.bearer())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/rentals/" + id).header("Authorization", admin.bearer())).andExpect(status().isOk()).andExpect(jsonPath("$.data.documents[0].type").value("RC"));
        String docId = JsonPath.read(mvc.perform(get("/api/v1/admin/rentals/" + id).header("Authorization", admin.bearer())).andReturn().getResponse().getContentAsString(), "$.data.documents[0].id");
        mvc.perform(get("/api/v1/admin/rentals/" + id + "/documents/" + docId + "/url").header("Authorization", admin.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.url").value(containsString("docs/RC")));
        mvc.perform(get("/api/v1/admin/rentals/" + id + "/documents/" + docId + "/url").header("Authorization", partner.bearer())).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where action = 'VEHICLE_DOCUMENT_VIEWED' and entity_id = ?", Integer.class, docId)).isEqualTo(1);

        mvc.perform(post("/api/v1/admin/rentals/" + id + "/approve").header("Authorization", admin.bearer())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/rentals").param("city", rentCity)).andExpect(jsonPath("$.meta.totalElements").value(1)).andExpect(jsonPath("$.data[0].dailyPrice").value(2800));
        mvc.perform(get("/api/v1/partner/rentals/" + id).header("Authorization", partner.bearer())).andExpect(jsonPath("$.data.documents[0].status").value("VERIFIED"));

        mvc.perform(post("/api/v1/partner/rentals/" + id + "/pause").header("Authorization", partner.bearer())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/rentals").param("city", rentCity)).andExpect(jsonPath("$.meta.totalElements").value(0));
        mvc.perform(post("/api/v1/partner/rentals/" + id + "/resume").header("Authorization", partner.bearer())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/rentals").param("city", rentCity)).andExpect(jsonPath("$.meta.totalElements").value(1));
    }

    @Test
    void rejectionNeedsAReasonAndTheHostCanFixAndResubmit() throws Exception {
        String id = createListing(partner, Fixtures.uniqueCity());
        addPhotos(partner, id, 3);
        addRc(partner, id);
        mvc.perform(post("/api/v1/partner/rentals/" + id + "/submit").header("Authorization", partner.bearer())).andExpect(status().isOk());
        mvc.perform(postJson("/api/v1/admin/rentals/" + id + "/reject", Map.of("reason", "")).header("Authorization", admin.bearer())).andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/admin/rentals/" + id + "/reject", Map.of("reason", "The RC is unreadable. Please upload a clearer scan.")).header("Authorization", admin.bearer())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/partner/rentals/" + id).header("Authorization", partner.bearer()))
                .andExpect(jsonPath("$.data.status").value("REJECTED")).andExpect(jsonPath("$.data.rejectReason").value(containsString("unreadable")));
        mvc.perform(post("/api/v1/partner/rentals/" + id + "/submit").header("Authorization", partner.bearer())).andExpect(status().isOk());
    }

    @Test
    void partnersCannotTouchEachOthersListings() throws Exception {
        String id = createListing(partner, Fixtures.uniqueCity());
        TestUser other = newPartner();
        mvc.perform(get("/api/v1/partner/rentals/" + id).header("Authorization", other.bearer())).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/partner/rentals/" + id + "/submit").header("Authorization", other.bearer())).andExpect(status().isNotFound());
        mvc.perform(postJson("/api/v1/partner/rentals/" + id + "/blackouts", Map.of("from", hoursFromNow(10).toString(), "to", hoursFromNow(20).toString())).header("Authorization", other.bearer())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/partner/rentals").header("Authorization", other.bearer())).andExpect(jsonPath("$.data[?(@.summary.id=='" + id + "')]").isEmpty());
    }

    @Test
    void validatesPricingAndLocations() throws Exception {
        Map<String, Object> bad = body("Pune");
        bad.put("dailyPrice", 10);
        bad.put("locations", List.of());
        mvc.perform(postJson("/api/v1/partner/rentals", bad).header("Authorization", partner.bearer())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[?(@.field=='dailyPrice')]").exists()).andExpect(jsonPath("$.error.details[?(@.field=='locations')]").exists());
        Map<String, Object> hourlyTooHigh = body("Pune");
        hourlyTooHigh.put("hourlyPrice", 3000);
        mvc.perform(postJson("/api/v1/partner/rentals", hourlyTooHigh).header("Authorization", partner.bearer())).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].field").value("hourlyPrice"));
        Map<String, Object> noPickup = body("Pune");
        noPickup.put("locations", List.of(Map.of("name", "Drop only", "address", "Somewhere", "pickup", false, "dropoff", true)));
        mvc.perform(postJson("/api/v1/partner/rentals", noPickup).header("Authorization", partner.bearer())).andExpect(status().isBadRequest());
    }

    @Test
    void bookingsOnAPartnersCarShowUpOnTheirDashboardAndList() throws Exception {
        TestUser u = register();
        String id = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        mvc.perform(get("/api/v1/partner/bookings").header("Authorization", partner.bearer())).andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(id));
        mvc.perform(get("/api/v1/partner/bookings").param("status", "COMPLETED").header("Authorization", partner.bearer())).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get("/api/v1/partner/dashboard").header("Authorization", partner.bearer())).andExpect(status().isOk()).andExpect(jsonPath("$.data.earningsCompleted").value(0));
        assertThat(UUID.fromString(id)).isNotNull();
    }
}
