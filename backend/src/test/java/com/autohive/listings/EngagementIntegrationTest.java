package com.autohive.listings;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.support.Fixtures;
import com.autohive.support.IntegrationTestBase;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class EngagementIntegrationTest extends IntegrationTestBase {

    TestUser seller;
    TestUser buyer;
    UUID listing;
    String city;

    @BeforeEach
    void setUp() throws Exception {
        TestUser s = register();
        mvc.perform(post("/api/v1/users/me/roles/seller").header("Authorization", s.bearer())).andExpect(status().isOk());
        seller = loginAs(s.email(), PASSWORD);
        buyer = register();
        city = Fixtures.uniqueCity();
        listing = Fixtures.saleListing(jdbc, UUID.fromString(seller.id()), city, "creta", "SX Petrol MT", 2021, 29000, 1, 1290000, "ACTIVE", Instant.now(), false);
    }

    private String auth(TestUser u) {
        return u.bearer();
    }

    // ------------------------------------------------------------------ favourites

    @Test
    void favouritesNeedLoginAndAreIdempotent() throws Exception {
        mvc.perform(put("/api/v1/favourites/" + listing)).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/favourites/" + listing).header("Authorization", auth(buyer))).andExpect(status().isNoContent());
        mvc.perform(put("/api/v1/favourites/" + listing).header("Authorization", auth(buyer))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/favourites/ids").header("Authorization", auth(buyer))).andExpect(jsonPath("$.data", hasSize(1))).andExpect(jsonPath("$.data[0]").value(listing.toString()));
        mvc.perform(get("/api/v1/favourites").header("Authorization", auth(buyer))).andExpect(jsonPath("$.data[0].listing.id").value(listing.toString()))
                .andExpect(jsonPath("$.data[0].priceDropped").value(false));
        mvc.perform(delete("/api/v1/favourites/" + listing).header("Authorization", auth(buyer))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/favourites/" + listing).header("Authorization", auth(buyer))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/favourites/ids").header("Authorization", auth(buyer))).andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void favouritesAreMarkedWhenThePriceDropsAndHiddenWhenTheListingGoesAway() throws Exception {
        mvc.perform(put("/api/v1/favourites/" + listing).header("Authorization", auth(buyer))).andExpect(status().isNoContent());
        jdbc.update("update sale_listings set asking_price = 1190000 where id = ?", listing);
        mvc.perform(get("/api/v1/favourites").header("Authorization", auth(buyer))).andExpect(jsonPath("$.data[0].priceDropped").value(true));
        jdbc.update("update sale_listings set status = 'SOLD' where id = ?", listing);
        mvc.perform(get("/api/v1/favourites").header("Authorization", auth(buyer))).andExpect(jsonPath("$.data", hasSize(0)));
        mvc.perform(put("/api/v1/favourites/" + listing).header("Authorization", auth(register()))).andExpect(status().isNotFound());
    }

    @Test
    void usersOnlySeeTheirOwnFavourites() throws Exception {
        mvc.perform(put("/api/v1/favourites/" + listing).header("Authorization", auth(buyer))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/favourites/ids").header("Authorization", auth(register()))).andExpect(jsonPath("$.data", hasSize(0)));
    }

    // ------------------------------------------------------------------ enquiries

    @Test
    void enquiryReachesTheSellerWithTheBuyersPhoneButNeverTheReverse() throws Exception {
        mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("message", "Is the car still available?")).header("Authorization", auth(buyer)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("NEW"))
                .andExpect(jsonPath("$.data.contactPhone").doesNotExist());

        mvc.perform(get("/api/v1/seller/enquiries").header("Authorization", auth(seller)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].buyerName").value("Test User"))
                .andExpect(jsonPath("$.data[0].contactPhone").value(buyer.phone()))
                .andExpect(jsonPath("$.data[0].message").value("Is the car still available?"));
        mvc.perform(get("/api/v1/seller/dashboard").header("Authorization", auth(seller))).andExpect(jsonPath("$.data.newEnquiries").value(1));

        String enquiryId = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/v1/me/enquiries").header("Authorization", auth(buyer))).andReturn().getResponse().getContentAsString(), "$.data[0].id");
        mvc.perform(postJson("/api/v1/seller/enquiries/" + enquiryId + "/reply", Map.of("reply", "Yes, you can see it this weekend.")).header("Authorization", auth(seller)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("RESPONDED"));
        mvc.perform(get("/api/v1/me/enquiries").header("Authorization", auth(buyer)))
                .andExpect(jsonPath("$.data[0].reply").value(containsString("this weekend"))).andExpect(jsonPath("$.data[0].status").value("RESPONDED"))
                .andExpect(jsonPath("$.data[0].listing.id").value(listing.toString()));
    }

    @Test
    void enquiryRulesAreEnforced() throws Exception {
        mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("message", "hello there"))).andExpect(status().isUnauthorized());
        mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("message", "hi")).header("Authorization", auth(buyer))).andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("message", "I am the seller")).header("Authorization", auth(seller))).andExpect(status().isConflict());
        mvc.perform(postJson("/api/v1/listings/" + UUID.randomUUID() + "/enquiries", Map.of("message", "hello there")).header("Authorization", auth(buyer))).andExpect(status().isNotFound());
        for (int i = 0; i < 3; i++) {
            mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("message", "message number " + i)).header("Authorization", auth(buyer))).andExpect(status().isCreated());
        }
        mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("message", "one too many")).header("Authorization", auth(buyer))).andExpect(status().isTooManyRequests());
    }

    @Test
    void callbackRequestNeedsNoMessage() throws Exception {
        mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("kind", "CALLBACK")).header("Authorization", auth(buyer)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.kind").value("CALLBACK"));
        mvc.perform(get("/api/v1/seller/enquiries").header("Authorization", auth(seller))).andExpect(jsonPath("$.data[0].kind").value("CALLBACK"));
    }

    @Test
    void anotherSellerCannotReadOrReplyToSomeoneElsesEnquiries() throws Exception {
        mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("message", "Is it available?")).header("Authorization", auth(buyer))).andExpect(status().isCreated());
        TestUser other = register();
        mvc.perform(post("/api/v1/users/me/roles/seller").header("Authorization", auth(other))).andExpect(status().isOk());
        other = loginAs(other.email(), PASSWORD);
        mvc.perform(get("/api/v1/seller/enquiries").header("Authorization", auth(other))).andExpect(jsonPath("$.data", hasSize(0)));
        String id = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/v1/me/enquiries").header("Authorization", auth(buyer))).andReturn().getResponse().getContentAsString(), "$.data[0].id");
        mvc.perform(postJson("/api/v1/seller/enquiries/" + id + "/reply", Map.of("reply", "gotcha")).header("Authorization", auth(other))).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ test drives

    private Map<String, Object> drive(long hoursFromNow) {
        return Map.of("preferredAt", Instant.now().plus(hoursFromNow, ChronoUnit.HOURS).toString(), "note", "Evening works best");
    }

    @Test
    void testDriveRequestsFollowNoticeAndWindowRules() throws Exception {
        mvc.perform(postJson("/api/v1/listings/" + listing + "/test-drives", drive(1)).header("Authorization", auth(buyer))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("preferredAt"));
        mvc.perform(postJson("/api/v1/listings/" + listing + "/test-drives", drive(24 * 40)).header("Authorization", auth(buyer))).andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/listings/" + listing + "/test-drives", drive(48)).header("Authorization", auth(seller))).andExpect(status().isConflict());
        mvc.perform(postJson("/api/v1/listings/" + listing + "/test-drives", drive(48)).header("Authorization", auth(buyer))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("REQUESTED"));
        mvc.perform(postJson("/api/v1/listings/" + listing + "/test-drives", drive(72)).header("Authorization", auth(buyer))).andExpect(status().isConflict());
    }

    @Test
    void sellerAcceptsThenCompletesATestDriveAndInvalidTransitionsAreRefused() throws Exception {
        mvc.perform(postJson("/api/v1/listings/" + listing + "/test-drives", drive(48)).header("Authorization", auth(buyer))).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/seller/dashboard").header("Authorization", auth(seller))).andExpect(jsonPath("$.data.pendingTestDrives").value(1));
        String id = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/v1/seller/test-drives").header("Authorization", auth(seller))).andExpect(jsonPath("$.data[0].contactPhone").value(buyer.phone()))
                .andReturn().getResponse().getContentAsString(), "$.data[0].id");

        patchStatus(id, "COMPLETED", seller).andExpect(status().isConflict()); // must be accepted first
        patchStatus(id, "ACCEPTED", seller).andExpect(status().isOk());
        patchStatus(id, "COMPLETED", seller).andExpect(status().isOk());
        patchStatus(id, "DECLINED", seller).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/me/test-drives").header("Authorization", auth(buyer))).andExpect(jsonPath("$.data[0].status").value("COMPLETED"));
    }

    @Test
    void buyerCanCancelAnOpenRequestAndThenRequestAgain() throws Exception {
        mvc.perform(postJson("/api/v1/listings/" + listing + "/test-drives", drive(48)).header("Authorization", auth(buyer))).andExpect(status().isCreated());
        String id = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/v1/me/test-drives").header("Authorization", auth(buyer))).andReturn().getResponse().getContentAsString(), "$.data[0].id");
        mvc.perform(post("/api/v1/me/test-drives/" + id + "/cancel").header("Authorization", auth(register()))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/me/test-drives/" + id + "/cancel").header("Authorization", auth(buyer))).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"));
        mvc.perform(post("/api/v1/me/test-drives/" + id + "/cancel").header("Authorization", auth(buyer))).andExpect(status().isConflict());
        mvc.perform(postJson("/api/v1/listings/" + listing + "/test-drives", drive(72)).header("Authorization", auth(buyer))).andExpect(status().isCreated());
    }

    @Test
    void sellerStatsReflectEngagement() throws Exception {
        mvc.perform(put("/api/v1/favourites/" + listing).header("Authorization", auth(buyer))).andExpect(status().isNoContent());
        mvc.perform(postJson("/api/v1/listings/" + listing + "/enquiries", Map.of("message", "Is it available?")).header("Authorization", auth(buyer))).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/seller/listings").header("Authorization", auth(seller)))
                .andExpect(jsonPath("$.data[?(@.summary.id=='" + listing + "')].stats.favourites").value(hasItem(1)))
                .andExpect(jsonPath("$.data[?(@.summary.id=='" + listing + "')].stats.enquiries").value(hasItem(1)));
        mvc.perform(get("/api/v1/seller/dashboard").header("Authorization", auth(seller))).andExpect(jsonPath("$.data.favouritesReceived").value(1));
    }

    private org.springframework.test.web.servlet.ResultActions patchStatus(String id, String st, TestUser u) throws Exception {
        return mvc.perform(patch("/api/v1/seller/test-drives/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("status", st))).header("Authorization", auth(u)));
    }
}
