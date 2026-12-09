package com.autohive.listings;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.support.Fixtures;
import com.autohive.support.IntegrationTestBase;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ListingSearchIntegrationTest extends IntegrationTestBase {

    String city;
    UUID seller;
    UUID swift;     // 2019 petrol AT hatchback, 48k km, 1 owner, 5.35L, newest after creta
    UUID creta;     // 2021 petrol MT SUV, 29k km, 1 owner, 12.9L
    UUID innova;    // 2018 diesel MT MUV, 98k km, 2 owners, 15.75L
    UUID pending;   // not visible
    UUID paused;    // not visible

    @BeforeEach
    void data() throws Exception {
        city = Fixtures.uniqueCity();
        seller = UUID.fromString(register().id());
        Instant now = Instant.now();
        swift = Fixtures.saleListing(jdbc, seller, city, "swift", "ZXi AMT Petrol", 2019, 48000, 1, 535000, "ACTIVE", now.minus(1, ChronoUnit.DAYS), false);
        creta = Fixtures.saleListing(jdbc, seller, city, "creta", "SX Petrol MT", 2021, 29000, 1, 1290000, "ACTIVE", now.minus(3, ChronoUnit.DAYS), true);
        innova = Fixtures.saleListing(jdbc, seller, city, "innova-crysta", "2.4 GX Diesel MT", 2018, 98000, 2, 1575000, "ACTIVE", now.minus(5, ChronoUnit.DAYS), false);
        pending = Fixtures.saleListing(jdbc, seller, city, "swift", "LXi Petrol MT", 2017, 70000, 3, 400000, "PENDING_REVIEW", null, false);
        paused = Fixtures.saleListing(jdbc, seller, city, "baleno", "Zeta Petrol MT", 2020, 30000, 1, 650000, "PAUSED", now, false);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder search(String... kv) {
        var r = get("/api/v1/listings").param("city", city);
        for (int i = 0; i < kv.length; i += 2) {
            r.param(kv[i], kv[i + 1]);
        }
        return r;
    }

    @Test
    void publicSearchNeedsNoLoginAndOnlyShowsActiveListings() throws Exception {
        mvc.perform(search())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.meta.totalElements").value(3))
                .andExpect(jsonPath("$.data[*].id", containsInAnyOrder(swift.toString(), creta.toString(), innova.toString())))
                .andExpect(jsonPath("$.data[*].id", not(containsInAnyOrder(pending.toString()))));
    }

    @Test
    void summaryCarriesWhatTheCardNeedsAndNothingPrivate() throws Exception {
        mvc.perform(search("model", "creta"))
                .andExpect(jsonPath("$.data[0].brand").value("Hyundai"))
                .andExpect(jsonPath("$.data[0].model").value("Creta"))
                .andExpect(jsonPath("$.data[0].fuel").value("PETROL"))
                .andExpect(jsonPath("$.data[0].transmission").value("MANUAL"))
                .andExpect(jsonPath("$.data[0].bodyType").value("SUV"))
                .andExpect(jsonPath("$.data[0].price").value(1290000))
                .andExpect(jsonPath("$.data[0].cover.url", containsString("img.test")))
                .andExpect(jsonPath("$.data[0].seller.name").exists())
                .andExpect(jsonPath("$.data[0].registrationNumber").doesNotExist())
                .andExpect(jsonPath("$.data[0].seller.email").doesNotExist())
                .andExpect(jsonPath("$.data[0].seller.phone").doesNotExist());
    }

    @Test
    void filtersByPriceYearKmOwnersFuelTransmissionBodyTypeAndBrand() throws Exception {
        mvc.perform(search("minPrice", "1000000", "maxPrice", "1400000")).andExpect(jsonPath("$.data[*].id", contains(creta.toString())));
        mvc.perform(search("minYear", "2020")).andExpect(jsonPath("$.data[*].id", contains(creta.toString())));
        mvc.perform(search("maxYear", "2018")).andExpect(jsonPath("$.data[*].id", contains(innova.toString())));
        mvc.perform(search("maxKm", "50000")).andExpect(jsonPath("$.data", hasSize(2)));
        mvc.perform(search("maxOwners", "1")).andExpect(jsonPath("$.data", hasSize(2)));
        mvc.perform(search("fuel", "DIESEL")).andExpect(jsonPath("$.data[*].id", contains(innova.toString())));
        mvc.perform(search("fuel", "diesel", "fuel", "petrol")).andExpect(jsonPath("$.data", hasSize(3)));
        mvc.perform(search("transmission", "AUTOMATIC")).andExpect(jsonPath("$.data[*].id", contains(swift.toString())));
        mvc.perform(search("bodyType", "MUV")).andExpect(jsonPath("$.data[*].id", contains(innova.toString())));
        mvc.perform(search("bodyType", "SUV", "bodyType", "HATCHBACK")).andExpect(jsonPath("$.data", hasSize(2)));
        mvc.perform(search("brand", "hyundai")).andExpect(jsonPath("$.data[*].id", contains(creta.toString())));
        mvc.perform(search("brand", "hyundai", "brand", "toyota")).andExpect(jsonPath("$.data", hasSize(2)));
        mvc.perform(search("minPrice", "9999999")).andExpect(jsonPath("$.meta.totalElements").value(0)).andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void combinedFiltersAreAnded() throws Exception {
        mvc.perform(search("fuel", "PETROL", "maxPrice", "1000000", "bodyType", "HATCHBACK"))
                .andExpect(jsonPath("$.data[*].id", contains(swift.toString())));
    }

    @Test
    void textSearchMatchesBrandModelAndVariantTokensCaseInsensitively() throws Exception {
        mvc.perform(search("q", "CRETA")).andExpect(jsonPath("$.data[*].id", contains(creta.toString())));
        mvc.perform(search("q", "hyundai creta sx")).andExpect(jsonPath("$.data[*].id", contains(creta.toString())));
        mvc.perform(search("q", "toyota diesel")).andExpect(jsonPath("$.data[*].id", contains(innova.toString())));
        mvc.perform(search("q", "creta swift")).andExpect(jsonPath("$.data", hasSize(0)));
        mvc.perform(search("q", "%")).andExpect(jsonPath("$.data", hasSize(0)));
        mvc.perform(search("q", "_")).andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void sortsByPriceAndNewestAndFeaturedFirstForRelevance() throws Exception {
        mvc.perform(search("sort", "price_asc")).andExpect(jsonPath("$.data[*].id", contains(swift.toString(), creta.toString(), innova.toString())));
        mvc.perform(search("sort", "price_desc")).andExpect(jsonPath("$.data[*].id", contains(innova.toString(), creta.toString(), swift.toString())));
        mvc.perform(search("sort", "newest")).andExpect(jsonPath("$.data[*].id", contains(swift.toString(), creta.toString(), innova.toString())));
        mvc.perform(search("sort", "relevance")).andExpect(jsonPath("$.data[0].id").value(creta.toString()));
        mvc.perform(search()).andExpect(jsonPath("$.data[0].id").value(creta.toString())); // default is relevance
    }

    @Test
    void paginatesWithMetadata() throws Exception {
        mvc.perform(search("sort", "price_asc", "size", "2", "page", "0"))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.meta.totalElements").value(3))
                .andExpect(jsonPath("$.meta.totalPages").value(2))
                .andExpect(jsonPath("$.meta.page").value(0));
        mvc.perform(search("sort", "price_asc", "size", "2", "page", "1"))
                .andExpect(jsonPath("$.data[*].id", contains(innova.toString())));
        mvc.perform(search("size", "9999")).andExpect(jsonPath("$.meta.size").value(48));
    }

    @Test
    void rejectsUnknownSortAndBadEnumValues() throws Exception {
        mvc.perform(search("sort", "cheapest")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
        mvc.perform(search("fuel", "STEAM")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("fuel"));
        mvc.perform(search("minPrice", "abc")).andExpect(status().isBadRequest());
    }

    // ---------- detail ----------

    @Test
    void detailShowsTrustProfileWithUnavailableForMissingFacts() throws Exception {
        mvc.perform(get("/api/v1/listings/" + creta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.id").value(creta.toString()))
                .andExpect(jsonPath("$.data.images", hasSize(3)))
                .andExpect(jsonPath("$.data.specs.engineCc").value(1497))
                .andExpect(jsonPath("$.data.specs.safetyFeatures").isNotEmpty())
                .andExpect(jsonPath("$.data.trust", hasSize(7)))
                .andExpect(jsonPath("$.data.trust[?(@.key=='REGISTRATION')].provenance").value("SELLER_PROVIDED"))
                .andExpect(jsonPath("$.data.trust[?(@.key=='INSURANCE')].provenance").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.data.trust[?(@.key=='ACCIDENT_DISCLOSURE')].provenance").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.data.trust[?(@.provenance=='VERIFIED')]").isEmpty())
                .andExpect(jsonPath("$.data.inspectionScore").doesNotExist())
                .andExpect(jsonPath("$.data.registrationNumber").doesNotExist());
    }

    @Test
    void detailCountsViewsAndHidesNonActiveListings() throws Exception {
        mvc.perform(get("/api/v1/listings/" + swift)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/listings/" + swift)).andExpect(jsonPath("$.data.viewCount").value(1));
        mvc.perform(get("/api/v1/listings/" + pending)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/listings/" + paused)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/listings/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void similarListingsExcludeTheListingItself() throws Exception {
        mvc.perform(get("/api/v1/listings/" + creta + "/similar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", not(containsInAnyOrder(creta.toString()))));
    }

    // ---------- compare ----------

    @Test
    void compareNeedsTwoOrThreeActiveListings() throws Exception {
        mvc.perform(get("/api/v1/listings/compare").param("ids", swift + "," + creta))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].specs.mileageKmpl").exists());
        mvc.perform(get("/api/v1/listings/compare").param("ids", swift.toString())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/listings/compare").param("ids", swift + "," + creta + "," + innova + "," + UUID.randomUUID()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/listings/compare").param("ids", swift + "," + pending)).andExpect(status().isNotFound());
    }

    // ---------- catalogue, home, credits ----------

    @Test
    void catalogueIsPublicAndNavigable() throws Exception {
        mvc.perform(get("/api/v1/catalogue/brands")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.slug=='hyundai')].name").value("Hyundai"));
        mvc.perform(get("/api/v1/catalogue/brands/hyundai/models")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.slug=='creta')].bodyType").value("SUV"));
        UUID modelId = jdbc.queryForObject("select id from vehicle_models where slug = 'creta'", UUID.class);
        mvc.perform(get("/api/v1/catalogue/models/" + modelId + "/variants")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name").value(org.hamcrest.Matchers.hasItem("SX Petrol MT")));
        mvc.perform(get("/api/v1/catalogue/cities")).andExpect(jsonPath("$.data[?(@.city=='" + city + "')].count").value(3));
    }

    @Test
    void homeAggregatesHeroBrandsBudgetsAndListings() throws Exception {
        mvc.perform(get("/api/v1/home")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hero.url").isNotEmpty())
                .andExpect(jsonPath("$.data.hero.attribution.author").isNotEmpty())
                .andExpect(jsonPath("$.data.hero.attribution.license").isNotEmpty())
                .andExpect(jsonPath("$.data.brands").isNotEmpty())
                .andExpect(jsonPath("$.data.budgets", hasSize(6)))
                .andExpect(jsonPath("$.data.stats.activeListings").isNumber())
                .andExpect(jsonPath("$.data.recent").isArray());
    }

    @Test
    void creditsListEveryExternalPhotoWithLicence() throws Exception {
        UUID vehicle = jdbc.queryForObject("select vehicle_id from sale_listings where id = ?", UUID.class, creta);
        jdbc.update("update vehicle_images set author='Jane Photographer', license='CC BY-SA 4.0', license_url='https://creativecommons.org/licenses/by-sa/4.0/', "
                + "source_url='https://commons.wikimedia.org/wiki/File:Test_" + vehicle + ".jpg', representative=true where vehicle_id = ? and position = 0", vehicle);
        mvc.perform(get("/api/v1/credits")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.author=='Jane Photographer')].license").value(org.hamcrest.Matchers.hasItem("CC BY-SA 4.0")));
    }
}
