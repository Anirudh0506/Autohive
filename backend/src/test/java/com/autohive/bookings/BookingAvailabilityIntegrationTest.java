package com.autohive.bookings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.bookings.service.BookingExpiryJob;
import com.autohive.support.Fixtures;
import com.autohive.support.RentalTestBase;
import com.autohive.rentals.repo.AvailabilityStore;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

/** The most important business rule: a car can never be booked twice for overlapping time. */
class BookingAvailabilityIntegrationTest extends RentalTestBase {

    @Autowired AvailabilityStore availability;

    private void insertBooking(UUID listing, String status, Instant from, Instant to, Instant holdExpires) {
        TestUser renter = null;
        try {
            renter = register();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        jdbc.update("insert into rental_bookings (booking_ref, rental_listing_id, renter_id, pickup_location_id, drop_location_id, start_at, end_at, status, hold_expires_at, "
                        + "base_amount, platform_fee, gst_amount, deposit_amount, total_amount) select ?, ?, ?::uuid, l.id, l.id, ?, ?, ?, ?, 1, 1, 1, 1, 4 from rental_locations l where l.rental_listing_id = ? limit 1",
                "T" + UUID.randomUUID().toString().substring(0, 10), listing, renter.id(), Timestamp.from(from), Timestamp.from(to), status,
                holdExpires == null ? null : Timestamp.from(holdExpires), listing);
    }

    // ------------------------------------------------------------------ the database constraint itself

    @Test
    void databaseRejectsOverlappingBlockingBookingsEvenIfApplicationCodeIsBypassed() {
        Instant from = hoursFromNow(48);
        insertBooking(rental.listingId(), "CONFIRMED", from, from.plus(1, ChronoUnit.DAYS), null);
        assertThatThrownBy(() -> insertBooking(rental.listingId(), "CONFIRMED", from.plus(6, ChronoUnit.HOURS), from.plus(30, ChronoUnit.HOURS), null))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ex_booking_no_overlap");
        assertThatThrownBy(() -> insertBooking(rental.listingId(), "PAYMENT_PENDING", from.minus(6, ChronoUnit.HOURS), from.plus(1, ChronoUnit.HOURS), hoursFromNow(5)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void backToBackBookingsAreAllowedAndPendingRequestsDoNotReserve() {
        Instant from = hoursFromNow(48);
        Instant mid = from.plus(1, ChronoUnit.DAYS);
        insertBooking(rental.listingId(), "CONFIRMED", from, mid, null);
        insertBooking(rental.listingId(), "CONFIRMED", mid, mid.plus(1, ChronoUnit.DAYS), null); // starts exactly when the other ends: [) ranges do not overlap
        insertBooking(rental.listingId(), "PENDING", from, mid, null);                           // awaiting approval: not blocking
        insertBooking(rental.listingId(), "CANCELLED", from, mid, null);
        insertBooking(rental.listingId(), "EXPIRED", from, mid, null);
        assertThat(blockingCount(rental.listingId())).isEqualTo(2);
    }

    @Test
    void anotherVehicleIsUnaffected() {
        Fixtures.Rental other = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "INSTANT");
        Instant from = hoursFromNow(48);
        insertBooking(rental.listingId(), "CONFIRMED", from, from.plus(1, ChronoUnit.DAYS), null);
        insertBooking(other.listingId(), "CONFIRMED", from, from.plus(1, ChronoUnit.DAYS), null);
    }

    // ------------------------------------------------------------------ through the API

    @Test
    void secondRenterIsRefusedForOverlappingDatesButNotForAdjacentOnes() throws Exception {
        Instant from = hoursFromNow(120); // far enough ahead that the day before still satisfies the minimum notice
        Instant to = from.plus(2, ChronoUnit.DAYS);
        TestUser a = register();
        TestUser b = register();
        bookOk(a, rental, from, to);
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, from.plus(1, ChronoUnit.DAYS), to.plus(1, ChronoUnit.DAYS))).header("Authorization", b.bearer()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("VEHICLE_UNAVAILABLE"));
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, from.minus(1, ChronoUnit.DAYS), from.plus(1, ChronoUnit.HOURS))).header("Authorization", b.bearer()))
                .andExpect(status().isConflict());
        bookOk(b, rental, to, to.plus(1, ChronoUnit.DAYS));                     // starts exactly when A ends
        bookOk(b, rental, from.minus(2, ChronoUnit.DAYS), from);               // ends exactly when A starts
        assertThat(blockingCount(rental.listingId())).isEqualTo(3);
    }

    @Test
    void fiftyRentersRacingForTheSameWindowProduceExactlyOneBooking() throws Exception {
        int n = 50;
        List<TestUser> renters = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            renters.add(register());
        }
        Instant from = hoursFromNow(72);
        Instant to = from.plus(2, ChronoUnit.DAYS);
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger created = new AtomicInteger();
        AtomicInteger refused = new AtomicInteger();
        AtomicInteger other = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (TestUser u : renters) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                int s = book(u, rental, from, to).getResponse().getStatus();
                if (s == 201) {
                    created.incrementAndGet();
                } else if (s == 409) {
                    refused.incrementAndGet();
                } else {
                    other.incrementAndGet();
                }
                return null;
            }));
        }
        ready.await();
        go.countDown();
        for (Future<?> f : futures) {
            f.get();
        }
        pool.shutdown();
        assertThat(created.get()).as("exactly one winner").isEqualTo(1);
        assertThat(refused.get()).isEqualTo(n - 1);
        assertThat(other.get()).as("no unexpected errors").isZero();
        assertThat(blockingCount(rental.listingId())).isEqualTo(1);
    }

    @Test
    void racingForStaggeredOverlappingWindowsNeverDoubleBooks() throws Exception {
        int n = 24;
        List<TestUser> renters = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            renters.add(register());
        }
        Instant base = hoursFromNow(96);
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            TestUser u = renters.get(i);
            Instant from = base.plus(i * 3L, ChronoUnit.HOURS);      // each window starts 3h after the previous one
            Instant to = from.plus(10, ChronoUnit.HOURS);          // and lasts 10h, so neighbours overlap heavily
            futures.add(pool.submit(() -> {
                go.await();
                return book(u, rental, from, to).getResponse().getStatus();
            }));
        }
        go.countDown();
        for (Future<Integer> f : futures) {
            assertThat(f.get()).isIn(201, 409);
        }
        pool.shutdown();
        // Whatever won, the accepted windows must be pairwise non-overlapping.
        Integer overlaps = jdbc.queryForObject("select count(*) from rental_bookings a join rental_bookings b on a.rental_listing_id = b.rental_listing_id and a.id < b.id "
                + "and a.period && b.period where a.rental_listing_id = ? and a.status in ('PAYMENT_PENDING','CONFIRMED','ACTIVE') and b.status in ('PAYMENT_PENDING','CONFIRMED','ACTIVE')", Integer.class, rental.listingId());
        assertThat(overlaps).isZero();
        assertThat(blockingCount(rental.listingId())).isBetween(1, 6); // windows 12h apart or more can coexist
    }

    @Test
    void doubleClickingTheSameRequestReturnsTheExistingBooking() throws Exception {
        TestUser u = register();
        Instant from = hoursFromNow(48);
        Instant to = from.plus(1, ChronoUnit.DAYS);
        String first = bookOk(u, rental, from, to);
        String second = bookOk(u, rental, from, to);
        assertThat(second).isEqualTo(first);
        assertThat(blockingCount(rental.listingId())).isEqualTo(1);
    }

    // ------------------------------------------------------------------ search reflects availability

    @Test
    void searchHidesCarsThatAreBookedBlockedOrHeldButShowsAdjacentWindows() throws Exception {
        Instant from = hoursFromNow(48);
        Instant to = from.plus(2, ChronoUnit.DAYS);
        TestUser u = register();
        bookOk(u, rental, from, to);
        var req = get("/api/v1/rentals").param("city", city);
        mvc.perform(get("/api/v1/rentals").param("city", city)).andExpect(jsonPath("$.meta.totalElements").value(1));            // no dates: listed
        mvc.perform(get("/api/v1/rentals").param("city", city).param("from", from.toString()).param("to", to.toString()))
                .andExpect(jsonPath("$.meta.totalElements").value(0)).andExpect(jsonPath("$.data", hasSize(0)));                    // held for this window
        mvc.perform(get("/api/v1/rentals").param("city", city).param("from", from.plus(1, ChronoUnit.DAYS).toString()).param("to", to.plus(1, ChronoUnit.DAYS).toString()))
                .andExpect(jsonPath("$.meta.totalElements").value(0));                                                              // partial overlap
        mvc.perform(get("/api/v1/rentals").param("city", city).param("from", to.toString()).param("to", to.plus(1, ChronoUnit.DAYS).toString()))
                .andExpect(jsonPath("$.meta.totalElements").value(1));                                                              // back to back
        assertThat(req).isNotNull();
    }

    @Test
    void anExpiredHoldNoLongerHidesTheCarEvenBeforeTheCleanupJobRuns() throws Exception {
        Instant from = hoursFromNow(48);
        Instant to = from.plus(1, ChronoUnit.DAYS);
        String id = bookOk(register(), rental, from, to);
        jdbc.update("update rental_bookings set hold_expires_at = now() - interval '1 minute' where id = ?::uuid", id);
        mvc.perform(get("/api/v1/rentals").param("city", city).param("from", from.toString()).param("to", to.toString())).andExpect(jsonPath("$.meta.totalElements").value(1));
        assertThat(bookingStatus(id)).isEqualTo("PAYMENT_PENDING"); // job has not run, yet the car is already bookable
    }

    @Test
    void newBookingReleasesAnExpiredHoldAndTheCleanupJobExpiresTheRest() throws Exception {
        Instant from = hoursFromNow(48);
        Instant to = from.plus(1, ChronoUnit.DAYS);
        String stale = bookOk(register(), rental, from, to);
        jdbc.update("update rental_bookings set hold_expires_at = now() - interval '1 minute' where id = ?::uuid", stale);
        String fresh = bookOk(register(), rental, from, to);   // would be impossible if the stale hold still counted
        assertThat(bookingStatus(stale)).isEqualTo("EXPIRED");
        assertThat(bookingStatus(fresh)).isEqualTo("PAYMENT_PENDING");

        Fixtures.Rental second = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "INSTANT");
        String other = bookOk(register(), second, from, to);
        jdbc.update("update rental_bookings set hold_expires_at = now() - interval '1 minute' where id = ?::uuid", other);
        new BookingExpiryJob(availability, java.time.Clock.systemUTC()).expireHolds();
        assertThat(bookingStatus(other)).isEqualTo("EXPIRED");
        assertThat(bookingStatus(fresh)).isEqualTo("PAYMENT_PENDING");
    }

    @Test
    void blackoutDatesBlockBookingAndSearch() throws Exception {
        Instant from = hoursFromNow(48);
        Instant to = from.plus(1, ChronoUnit.DAYS);
        mvc.perform(postJson("/api/v1/partner/rentals/" + rental.listingId() + "/blackouts", java.util.Map.of("from", from.toString(), "to", to.toString(), "reason", "MAINTENANCE"))
                .header("Authorization", partner.bearer())).andExpect(status().isOk()).andExpect(jsonPath("$.data.blackouts", hasSize(1)));
        mvc.perform(postJson("/api/v1/partner/rentals/" + rental.listingId() + "/blackouts", java.util.Map.of("from", from.plus(2, ChronoUnit.HOURS).toString(), "to", to.plus(2, ChronoUnit.HOURS).toString()))
                .header("Authorization", partner.bearer())).andExpect(status().isConflict());   // overlaps another blocked period
        mvc.perform(get("/api/v1/rentals").param("city", city).param("from", from.toString()).param("to", to.toString())).andExpect(jsonPath("$.meta.totalElements").value(0));
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, from, to)).header("Authorization", register().bearer())).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/rentals/" + rental.listingId() + "/availability").param("from", from.minus(1, ChronoUnit.DAYS).toString()).param("to", to.plus(1, ChronoUnit.DAYS).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].reason").value("BLACKOUT")).andExpect(jsonPath("$.data[0].renter").doesNotExist());
    }

    @Test
    void partnerCannotBlockDatesThatAlreadyHaveABooking() throws Exception {
        Instant from = hoursFromNow(48);
        bookOk(register(), rental, from, from.plus(1, ChronoUnit.DAYS));
        mvc.perform(postJson("/api/v1/partner/rentals/" + rental.listingId() + "/blackouts", java.util.Map.of("from", from.toString(), "to", from.plus(1, ChronoUnit.DAYS).toString()))
                .header("Authorization", partner.bearer())).andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ guard rails

    @Test
    void bookingRulesAreEnforced() throws Exception {
        TestUser u = register();
        Instant from = hoursFromNow(48);
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, from, from.plus(1, ChronoUnit.DAYS)))).andExpect(status().isUnauthorized());
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, from, from.plus(1, ChronoUnit.HOURS))).header("Authorization", u.bearer())).andExpect(status().isBadRequest());          // under minimum duration
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, from, from.minus(1, ChronoUnit.HOURS))).header("Authorization", u.bearer())).andExpect(status().isBadRequest());         // ends before it starts
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, hoursFromNow(1), hoursFromNow(10))).header("Authorization", u.bearer())).andExpect(status().isBadRequest());           // not enough notice
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, from, from.plus(40, ChronoUnit.DAYS))).header("Authorization", u.bearer())).andExpect(status().isBadRequest());         // too long
        mvc.perform(postJson("/api/v1/bookings", bookingBody(rental, from, from.plus(1, ChronoUnit.DAYS))).header("Authorization", partner.bearer())).andExpect(status().isConflict());     // own car
        var wrongLocation = bookingBody(rental, from, from.plus(1, ChronoUnit.DAYS)).entrySet().stream().collect(java.util.stream.Collectors.toMap(java.util.Map.Entry::getKey, e -> (Object) e.getValue()));
        wrongLocation.put("pickupLocationId", rental.dropId().toString());                                                                                                                  // drop-only point used for pickup
        mvc.perform(postJson("/api/v1/bookings", wrongLocation).header("Authorization", u.bearer())).andExpect(status().isBadRequest());
        Fixtures.Rental paused = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "INSTANT", "PAUSED");
        mvc.perform(postJson("/api/v1/bookings", bookingBody(paused, from, from.plus(1, ChronoUnit.DAYS))).header("Authorization", u.bearer())).andExpect(status().isNotFound());
        assertThat(blockingCount(rental.listingId())).isZero();
    }

    @Test
    void renterCannotHaveMoreThanThreeUnfinishedBookings() throws Exception {
        TestUser u = register();
        for (int i = 0; i < 3; i++) {
            Fixtures.Rental r = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "INSTANT");
            bookOk(u, r, hoursFromNow(48 + i), hoursFromNow(72 + i));
        }
        Fixtures.Rental fourth = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "INSTANT");
        mvc.perform(postJson("/api/v1/bookings", bookingBody(fourth, hoursFromNow(48), hoursFromNow(72))).header("Authorization", u.bearer())).andExpect(status().isConflict());
    }

    @Test
    void publicRentalEndpointsNeedNoLoginAndNeverExposeRenters() throws Exception {
        bookOk(register(), rental, hoursFromNow(48), hoursFromNow(72));
        mvc.perform(get("/api/v1/rentals/" + rental.listingId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.locations", hasSize(2))).andExpect(jsonPath("$.data.cancellationTiers[0].minHoursBeforePickup").value(48))
                .andExpect(jsonPath("$.data.summary.dailyPrice").value(2000)).andExpect(jsonPath("$.data.summary.partner.name").exists());
        mvc.perform(post("/api/v1/rentals/" + rental.listingId() + "/quote").contentType("application/json")
                        .content("{\"startAt\":\"" + hoursFromNow(48) + "\",\"endAt\":\"" + hoursFromNow(96) + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalAmount").value(10192.0));
        mvc.perform(get("/api/v1/rentals/" + rental.listingId() + "/availability")).andExpect(status().isOk()).andExpect(jsonPath("$.data[0].reason").value("BOOKED"));
    }
}
