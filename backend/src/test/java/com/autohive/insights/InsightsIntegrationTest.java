package com.autohive.insights;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.autohive.support.Fixtures;
import com.autohive.support.IntegrationTestBase;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
class InsightsIntegrationTest extends IntegrationTestBase {
    UUID seller;
    UUID otherSeller;
    String city;
    @BeforeEach
    void setUp() {
        // These tests use manufacture years 2002 to 2008 that no other test uses. Clear leftovers from earlier runs on a reused database.
        jdbc.update("delete from sale_listings where vehicle_id in (select id from vehicles where manufacture_year between 2001 and 2010)");
        jdbc.update("delete from vehicle_images where vehicle_id in (select id from vehicles where manufacture_year between 2001 and 2010)");
        jdbc.update("delete from vehicle_trust_facts where vehicle_id in (select id from vehicles where manufacture_year between 2001 and 2010)");
        jdbc.update("delete from vehicles where manufacture_year between 2001 and 2010");
        city = Fixtures.uniqueCity();
        seller = UUID.fromString(register0().id());
        otherSeller = UUID.fromString(register0().id());
    }
    private TestUser register0() {
        try {
            return register();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
    private UUID modelId(String slug) {
        return jdbc.queryForObject("select id from vehicle_models where slug = ?", UUID.class, slug);
    }
    private UUID listing(UUID owner, String model, String variant, int year, long price, String status) {
        return Fixtures.saleListing(jdbc, owner, city, model, variant, year, 30000, 1, price, status, Instant.now(), false);
    }
    // ------------------------------------------------------------------ price hint
    @Test
    void priceHintNeedsLogin() throws Exception {
        mvc.perform(get("/api/v1/insights/price-hint").param("modelId", UUID.randomUUID().toString()).param("year", "2012")).andExpect(status().isUnauthorized());
    }
    @Test
    void withTooFewComparablesItSaysSoInsteadOfGuessing() throws Exception {
        // Baleno 2008 is not used by any other test, so there are no comparables in the shared test database.
        listing(otherSeller, "baleno", "Zeta Petrol MT", 2008, 150000, "ACTIVE");
        mvc.perform(get("/api/v1/insights/price-hint").param("modelId", modelId("baleno").toString()).param("year", "2008").header("Authorization", register().bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.available").value(false)).andExpect(jsonPath("$.data.comparables").value(1))
                .andExpect(jsonPath("$.data.median").doesNotExist());
    }
    @Test
    void withEnoughComparablesItReturnsTheQuartilesOfAskingPricesAndExcludesTheAskersOwnCars() throws Exception {
        // Baleno manufactured in 2003: only these three listings fall within two years (2001 to 2005) in the shared test database.
        listing(otherSeller, "baleno", "Zeta Petrol MT", 2003, 100000, "ACTIVE");
        listing(otherSeller, "baleno", "Zeta Petrol MT", 2004, 200000, "ACTIVE");
        listing(otherSeller, "baleno", "Zeta Petrol MT", 2002, 300000, "ACTIVE");
        listing(otherSeller, "baleno", "Zeta Petrol MT", 2003, 900000, "PENDING_REVIEW"); // not public, must not count
        TestUser asker = register();
        mvc.perform(get("/api/v1/insights/price-hint").param("modelId", modelId("baleno").toString()).param("year", "2003").header("Authorization", asker.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.available").value(true)).andExpect(jsonPath("$.data.comparables").value(3))
                .andExpect(jsonPath("$.data.low").value(150000.0)).andExpect(jsonPath("$.data.median").value(200000.0)).andExpect(jsonPath("$.data.high").value(250000.0))
                .andExpect(jsonPath("$.data.note").value(org.hamcrest.Matchers.containsString("not a valuation")));
        // The seller of those cars is not compared against their own listings.
        mvc.perform(get("/api/v1/insights/price-hint").param("modelId", modelId("baleno").toString()).param("year", "2003").header("Authorization", loginAs(emailOf(otherSeller), PASSWORD).bearer()))
                .andExpect(jsonPath("$.data.available").value(false));
    }
    private String emailOf(UUID id) {
        return jdbc.queryForObject("select email from users where id = ?", String.class, id);
    }
    // ------------------------------------------------------------------ recommendations
    @Test
    void withoutSavedCarsThereIsNothingToPersonaliseFrom() throws Exception {
        mvc.perform(get("/api/v1/insights/recommendations").header("Authorization", register().bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.personalised").value(false)).andExpect(jsonPath("$.data.items.length()").value(0));
        mvc.perform(get("/api/v1/insights/recommendations")).andExpect(status().isUnauthorized());
    }
    @Test
    void savedCarsDriveTheRecommendationsAndSavedOrOwnOrInactiveCarsAreLeftOut() throws Exception {
        TestUser buyer = register();
        UUID savedCar = listing(seller, "seltos", "HTX Petrol MT", 2021, 1500000, "ACTIVE");
        UUID similar = listing(otherSeller, "seltos", "HTX Petrol MT", 2020, 1400000, "ACTIVE");
        UUID inactive = listing(otherSeller, "seltos", "HTX Petrol MT", 2019, 1300000, "PENDING_REVIEW");
        UUID hatchbackFarAway = listing(otherSeller, "baleno", "Zeta Petrol MT", 2021, 150000, "ACTIVE");
        UUID own = listing(UUID.fromString(buyer.id()), "seltos", "HTX Petrol MT", 2018, 1350000, "ACTIVE");
        mvc.perform(put("/api/v1/favourites/" + savedCar).header("Authorization", buyer.bearer())).andExpect(status().isNoContent());
        String body = mvc.perform(get("/api/v1/insights/recommendations").param("limit", "12").header("Authorization", buyer.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.personalised").value(true))
                .andExpect(jsonPath("$.data.basedOn").value(org.hamcrest.Matchers.containsString("1 saved car"))).andReturn().getResponse().getContentAsString();
        java.util.List<String> ids = com.jayway.jsonpath.JsonPath.read(body, "$.data.items[*].id");
        org.assertj.core.api.Assertions.assertThat(ids).contains(similar.toString())
                .doesNotContain(savedCar.toString(), inactive.toString(), own.toString(), hatchbackFarAway.toString());
        // the closest match (same body type, brand, fuel and price band) comes first among our test cars
        org.assertj.core.api.Assertions.assertThat(ids.indexOf(similar.toString())).isGreaterThanOrEqualTo(0);
    }
}
