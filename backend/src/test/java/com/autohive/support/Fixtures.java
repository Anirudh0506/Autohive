package com.autohive.support;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.JdbcTemplate;

/** Direct-SQL builders for test data. Each test uses a unique city so tests never see each other's rows. */
public final class Fixtures {
    private static final AtomicInteger SEQ = new AtomicInteger(1000);

    private Fixtures() {}

    public static String uniqueCity() {
        return "Testville" + UUID.randomUUID().toString().substring(0, 8);
    }

    public static UUID variantId(JdbcTemplate jdbc, String modelSlug, String variantName) {
        return jdbc.queryForObject(
                "select v.id from vehicle_variants v join vehicle_models m on m.id = v.model_id where m.slug = ? and v.name = ?",
                UUID.class, modelSlug, variantName);
    }

    /** Creates vehicle + 3 photos + a registration fact + sale listing. Returns the listing id. */
    public static UUID saleListing(JdbcTemplate jdbc, UUID sellerId, String city, String modelSlug, String variantName, int year, int km,
                                   int owners, long price, String status, Instant publishedAt, boolean featured) {
        UUID vehicle = UUID.randomUUID();
        UUID listing = UUID.randomUUID();
        UUID variant = variantId(jdbc, modelSlug, variantName);
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        String plate = "TS09" + (char) ('A' + r.nextInt(26)) + (char) ('A' + r.nextInt(26)) + String.format("%04d", r.nextInt(10000)) + "";
        plate = plate.length() > 12 ? plate.substring(0, 12) : plate;
        jdbc.update("insert into vehicles (id, owner_id, variant_id, registration_number, registration_rto, manufacture_year, registration_year, "
                + "km_driven, owners_count, colour) values (?,?,?,?,?,?,?,?,?,?)",
                vehicle, sellerId, variant, plate, "TS09", year, year, km, owners, "White");
        for (int i = 0; i < 3; i++) {
            jdbc.update("insert into vehicle_images (vehicle_id, url, thumb_url, kind, position, is_cover) values (?,?,?,?,?,?)",
                    vehicle, "https://img.test/" + vehicle + "/" + i + ".jpg", "https://img.test/" + vehicle + "/" + i + "-t.jpg",
                    i == 2 ? "INTERIOR" : "EXTERIOR", i, i == 0);
        }
        jdbc.update("insert into vehicle_trust_facts (vehicle_id, fact_key, provenance, value) values (?, 'REGISTRATION', 'SELLER_PROVIDED', ?)",
                vehicle, "Registered under RTO TS09");
        jdbc.update("insert into sale_listings (id, vehicle_id, seller_id, title, description, asking_price, city, locality, status, published_at, featured) "
                + "values (?,?,?,?,?,?,?,?,?,?,?)",
                listing, vehicle, sellerId, year + " " + modelSlug + " " + variantName, "Test listing", price, city, "Centre", status,
                publishedAt == null ? null : java.sql.Timestamp.from(publishedAt), featured);
        return listing;
    }
}
