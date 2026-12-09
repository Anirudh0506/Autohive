package com.autohive.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.autohive.common.storage.StorageService;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.MvcResult;

/** Shared helpers for rental tests: partners, renters, windows and booking calls. */
public abstract class RentalTestBase extends IntegrationTestBase {

    protected static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    protected TestUser partner;
    protected TestUser admin;
    protected Fixtures.Rental rental;
    protected String city;

    @BeforeEach
    void rentalSetUp() throws Exception {
        when(storage.presignUpload(any(), any(), any(), anyLong())).thenAnswer(inv ->
                new StorageService.PresignedUpload("http://storage.test/put/" + inv.getArgument(1), inv.getArgument(1), inv.getArgument(2), inv.getArgument(3), 600));
        when(storage.stat(any(), any())).thenReturn(Optional.of(new StorageService.ObjectInfo(1000, "image/png")));
        when(storage.readPrefix(any(), any(), any(Integer.class))).thenReturn(PNG);
        when(storage.publicUrl(any())).thenAnswer(inv -> "http://cdn.test/" + inv.getArgument(0));
        when(storage.presignDownload(any(), any(), any())).thenAnswer(inv -> "http://storage.test/get/" + inv.getArgument(1));
        admin = admin();
        partner = newPartner();
        city = Fixtures.uniqueCity();
        rental = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "INSTANT");
    }

    protected TestUser newPartner() throws Exception {
        TestUser u = register();
        mvc.perform(post("/api/v1/admin/users/" + u.id() + "/roles/RENTAL_PARTNER").header("Authorization", admin.bearer()));
        return loginAs(u.email(), PASSWORD); // a fresh token carries the new role
    }

    protected static Instant hoursFromNow(long h) {
        return Instant.now().plus(h, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES);
    }

    protected Map<String, Object> bookingBody(Fixtures.Rental r, Instant from, Instant to) {
        return Map.of("rentalId", r.listingId().toString(), "startAt", from.toString(), "endAt", to.toString(),
                "pickupLocationId", r.pickupId().toString(), "dropLocationId", r.dropId().toString());
    }

    protected MvcResult book(TestUser u, Fixtures.Rental r, Instant from, Instant to) throws Exception {
        return mvc.perform(postJson("/api/v1/bookings", bookingBody(r, from, to)).header("Authorization", u.bearer())).andReturn();
    }

    protected String bookOk(TestUser u, Fixtures.Rental r, Instant from, Instant to) throws Exception {
        MvcResult res = book(u, r, from, to);
        if (res.getResponse().getStatus() != 201) {
            throw new AssertionError("booking failed " + res.getResponse().getStatus() + ": " + res.getResponse().getContentAsString());
        }
        return JsonPath.read(res.getResponse().getContentAsString(), "$.data.id");
    }

    protected String bookingStatus(String bookingId) {
        return jdbc.queryForObject("select status from rental_bookings where id = ?::uuid", String.class, bookingId);
    }

    protected int blockingCount(UUID listingId) {
        return jdbc.queryForObject("select count(*) from rental_bookings where rental_listing_id = ? and status in ('PAYMENT_PENDING','CONFIRMED','ACTIVE')", Integer.class, listingId);
    }

    /** Fills driver details, licence photo and terms so that payment can start. */
    protected void completeCheckout(TestUser u, String bookingId) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/bookings/" + bookingId + "/driver")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("driverName", "Asha Rao", "driverPhone", "9876543210", "licenceNumber", "DL0420110012345")))
                .header("Authorization", u.bearer())).andReturn();
        String up = mvc.perform(postJson("/api/v1/bookings/" + bookingId + "/licence/upload-url", Map.of("contentType", "image/png", "sizeBytes", 1000))
                .header("Authorization", u.bearer())).andReturn().getResponse().getContentAsString();
        String key = JsonPath.read(up, "$.data.key");
        mvc.perform(postJson("/api/v1/bookings/" + bookingId + "/licence/confirm", Map.of("key", key)).header("Authorization", u.bearer())).andReturn();
        mvc.perform(post("/api/v1/bookings/" + bookingId + "/accept-terms").header("Authorization", u.bearer())).andReturn();
    }

    protected String initiate(TestUser u, String bookingId) throws Exception {
        MvcResult r = mvc.perform(postJson("/api/v1/payments/initiate", Map.of("bookingId", bookingId)).header("Authorization", u.bearer())).andReturn();
        if (r.getResponse().getStatus() != 200) {
            throw new AssertionError("initiate failed " + r.getResponse().getStatus() + ": " + r.getResponse().getContentAsString());
        }
        return JsonPath.read(r.getResponse().getContentAsString(), "$.data.id");
    }

    /** Runs the (labelled, simulated) checkout for a booking and returns the HTTP status. */
    protected int pay(TestUser u, String bookingId) throws Exception {
        String paymentId = initiate(u, bookingId);
        return mvc.perform(post("/api/v1/payments/" + paymentId + "/dev/simulate").header("Authorization", u.bearer())).andReturn().getResponse().getStatus();
    }

    protected String confirmedBooking(TestUser u, Fixtures.Rental r, Instant from, Instant to) throws Exception {
        String id = bookOk(u, r, from, to);
        completeCheckout(u, id);
        int s = pay(u, id);
        if (s != 200) {
            throw new AssertionError("payment failed with " + s);
        }
        return id;
    }

    @SuppressWarnings("unused")
    private void unused() throws Exception {
        mvc.perform(get("/"));
    }
}
