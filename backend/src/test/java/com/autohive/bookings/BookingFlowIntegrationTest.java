package com.autohive.bookings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autohive.support.Fixtures;
import com.autohive.support.RentalTestBase;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class BookingFlowIntegrationTest extends RentalTestBase {

    // ------------------------------------------------------------------ payment

    @Test
    void paymentIsRefusedUntilDriverDetailsLicenceAndTermsAreComplete() throws Exception {
        TestUser u = register();
        String id = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        mvc.perform(postJson("/api/v1/payments/initiate", Map.of("bookingId", id)).header("Authorization", u.bearer()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.message").value(containsString("driver details")))
                .andExpect(jsonPath("$.error.message").value(containsString("licence")))
                .andExpect(jsonPath("$.error.message").value(containsString("terms")));
        completeCheckout(u, id);
        mvc.perform(postJson("/api/v1/payments/initiate", Map.of("bookingId", id)).header("Authorization", u.bearer())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(7596.0)).andExpect(jsonPath("$.data.simulated").value(true)).andExpect(jsonPath("$.data.gateway").value("DEV_SIMULATED"));
    }

    @Test
    void paymentConfirmsTheBookingAfterBackendSignatureVerification() throws Exception {
        TestUser u = register();
        String id = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, id);
        String paymentId = initiate(u, id);
        assertThat(bookingStatus(id)).isEqualTo("PAYMENT_PENDING");

        // A forged callback is rejected and changes nothing.
        String order = jdbc.queryForObject("select gateway_order_id from payments where id = ?::uuid", String.class, paymentId);
        mvc.perform(postJson("/api/v1/payments/" + paymentId + "/verify", Map.of("orderId", order, "paymentId", "dev_pay_forged", "signature", "deadbeef")).header("Authorization", u.bearer()))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.error.code").value("PAYMENT_VERIFICATION_FAILED"));
        assertThat(bookingStatus(id)).isEqualTo("PAYMENT_PENDING");
        assertThat(jdbc.queryForObject("select status from payments where id = ?::uuid", String.class, paymentId)).isEqualTo("CREATED");

        mvc.perform(post("/api/v1/payments/" + paymentId + "/dev/simulate").header("Authorization", u.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SUCCEEDED"));
        assertThat(bookingStatus(id)).isEqualTo("CONFIRMED");

        // Repeating the callback is harmless.
        mvc.perform(post("/api/v1/payments/" + paymentId + "/dev/simulate").header("Authorization", u.bearer())).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from rental_bookings where id = ?::uuid and status = 'CONFIRMED'", Integer.class, id)).isEqualTo(1);

        mvc.perform(get("/api/v1/bookings/" + id).header("Authorization", u.bearer()))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED")).andExpect(jsonPath("$.data.paid").value(true)).andExpect(jsonPath("$.data.paymentMode").value("DEV_SIMULATED"))
                .andExpect(jsonPath("$.data.holdExpiresAt").doesNotExist());
        mvc.perform(get("/api/v1/bookings/" + id + "/receipt").header("Authorization", u.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.receiptNo").value(containsString("RC-AH"))).andExpect(jsonPath("$.data.notice").value(containsString("simulated")))
                .andExpect(jsonPath("$.data.amountPaid").value(7596.0));
    }

    @Test
    void anotherUserCannotPayForOrViewSomeoneElsesBooking() throws Exception {
        TestUser u = register();
        TestUser intruder = register();
        String id = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, id);
        String paymentId = initiate(u, id);
        mvc.perform(get("/api/v1/bookings/" + id).header("Authorization", intruder.bearer())).andExpect(status().isNotFound());
        mvc.perform(postJson("/api/v1/payments/initiate", Map.of("bookingId", id)).header("Authorization", intruder.bearer())).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/payments/" + paymentId + "/dev/simulate").header("Authorization", intruder.bearer())).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/bookings/" + id + "/cancel").header("Authorization", intruder.bearer())).andExpect(status().isNotFound());
        assertThat(bookingStatus(id)).isEqualTo("PAYMENT_PENDING");
    }

    @Test
    void cannotStartPaymentOnceTheHoldHasExpired() throws Exception {
        TestUser u = register();
        String id = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, id);
        jdbc.update("update rental_bookings set hold_expires_at = now() - interval '1 minute' where id = ?::uuid", id);
        mvc.perform(postJson("/api/v1/payments/initiate", Map.of("bookingId", id)).header("Authorization", u.bearer())).andExpect(status().isGone())
                .andExpect(jsonPath("$.error.code").value("HOLD_EXPIRED"));
    }

    @Test
    void aLatePaymentRevivesTheBookingIfTheDatesAreStillFree() throws Exception {
        TestUser u = register();
        String id = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, id);
        String paymentId = initiate(u, id);
        jdbc.update("update rental_bookings set hold_expires_at = now() - interval '1 minute' where id = ?::uuid", id);
        mvc.perform(post("/api/v1/payments/" + paymentId + "/dev/simulate").header("Authorization", u.bearer())).andExpect(status().isOk());
        assertThat(bookingStatus(id)).isEqualTo("CONFIRMED");
    }

    @Test
    void aLatePaymentIsRefundedInFullIfSomeoneElseTookTheDates() throws Exception {
        TestUser slow = register();
        TestUser quick = register();
        Instant from = hoursFromNow(72);
        Instant to = hoursFromNow(96);
        String slowId = bookOk(slow, rental, from, to);
        completeCheckout(slow, slowId);
        String paymentId = initiate(slow, slowId);
        jdbc.update("update rental_bookings set hold_expires_at = now() - interval '1 minute' where id = ?::uuid", slowId);
        String quickId = bookOk(quick, rental, from, to);          // takes over the released dates
        completeCheckout(quick, quickId);
        assertThat(pay(quick, quickId)).isEqualTo(200);

        mvc.perform(post("/api/v1/payments/" + paymentId + "/dev/simulate").header("Authorization", slow.bearer()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("VEHICLE_UNAVAILABLE")).andExpect(jsonPath("$.error.message").value(containsString("refunded in full")));
        assertThat(bookingStatus(slowId)).isEqualTo("EXPIRED");
        assertThat(bookingStatus(quickId)).isEqualTo("CONFIRMED");
        assertThat(jdbc.queryForObject("select status from payments where id = ?::uuid", String.class, paymentId)).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("select amount from refunds where payment_id = ?::uuid", java.math.BigDecimal.class, paymentId)).isEqualByComparingTo("7596.00");
        assertThat(blockingCount(rental.listingId())).isEqualTo(1);
    }

    // ------------------------------------------------------------------ cancellation and refunds

    @Test
    void cancellingEarlyRefundsEverythingAndFreesTheDates() throws Exception {
        TestUser u = register();
        Instant from = hoursFromNow(72);
        Instant to = from.plus(2, ChronoUnit.DAYS);
        String id = confirmedBooking(u, rental, from, to);
        mvc.perform(get("/api/v1/bookings/" + id + "/cancellation-preview").header("Authorization", u.bearer()))
                .andExpect(jsonPath("$.data.refundPercent").value(100)).andExpect(jsonPath("$.data.refundAmount").value(10192.0));
        mvc.perform(post("/api/v1/bookings/" + id + "/cancel").header("Authorization", u.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED")).andExpect(jsonPath("$.data.refundAmount").value(10192.0));
        assertThat(jdbc.queryForObject("select status from payments where booking_id = ?::uuid", String.class, id)).isEqualTo("REFUNDED");
        bookOk(register(), rental, from, to); // the car is free again
        mvc.perform(post("/api/v1/bookings/" + id + "/cancel").header("Authorization", u.bearer())).andExpect(status().isConflict()); // not twice
    }

    @Test
    void lateCancellationFollowsTheTieredPolicyAndAlwaysReturnsTheDeposit() throws Exception {
        // 30 hours before pickup: 50% of the rental charge (4000 + 400 fee + 792 GST = 5192) plus the 5000 deposit
        TestUser u = register();
        Fixtures.Rental r = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "INSTANT");
        String id = confirmedBooking(u, r, hoursFromNow(31), hoursFromNow(31 + 48));
        mvc.perform(get("/api/v1/bookings/" + id + "/cancellation-preview").header("Authorization", u.bearer()))
                .andExpect(jsonPath("$.data.refundPercent").value(50)).andExpect(jsonPath("$.data.refundAmount").value(7596.0)).andExpect(jsonPath("$.data.depositRefund").value(5000.0));
        mvc.perform(post("/api/v1/bookings/" + id + "/cancel").header("Authorization", u.bearer())).andExpect(jsonPath("$.data.refundAmount").value(7596.0));
        assertThat(jdbc.queryForObject("select status from payments where booking_id = ?::uuid", String.class, id)).isEqualTo("PARTIALLY_REFUNDED");

        // 5 hours before pickup: no refund of the rental charge, deposit still returned
        Fixtures.Rental r2 = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "INSTANT");
        String id2 = confirmedBooking(u, r2, hoursFromNow(5), hoursFromNow(5 + 48));
        mvc.perform(get("/api/v1/bookings/" + id2 + "/cancellation-preview").header("Authorization", u.bearer()))
                .andExpect(jsonPath("$.data.refundPercent").value(0)).andExpect(jsonPath("$.data.refundAmount").value(5000.0));
    }

    @Test
    void cancellingAnUnpaidBookingNeedsNoRefundAndReleasesTheHold() throws Exception {
        TestUser u = register();
        Instant from = hoursFromNow(72);
        String id = bookOk(u, rental, from, from.plus(1, ChronoUnit.DAYS));
        mvc.perform(post("/api/v1/bookings/" + id + "/cancel").contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Plans changed\"}").header("Authorization", u.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.cancelReason").value("Plans changed")).andExpect(jsonPath("$.data.refundAmount").doesNotExist());
        assertThat(blockingCount(rental.listingId())).isZero();
    }

    @Test
    void hostCancellationRefundsTheRenterInFull() throws Exception {
        TestUser u = register();
        String id = confirmedBooking(u, rental, hoursFromNow(10), hoursFromNow(34));
        mvc.perform(post("/api/v1/partner/bookings/" + id + "/cancel").contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Car broke down\"}").header("Authorization", partner.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED")).andExpect(jsonPath("$.data.refundAmount").isNumber());
        mvc.perform(get("/api/v1/bookings/" + id).header("Authorization", u.bearer())).andExpect(jsonPath("$.data.cancelReason").value(containsString("Car broke down")));
        assertThat(jdbc.queryForObject("select sum(amount) from refunds where booking_id = ?::uuid", java.math.BigDecimal.class, id))
                .isEqualByComparingTo(jdbc.queryForObject("select total_amount from rental_bookings where id = ?::uuid", java.math.BigDecimal.class, id));
    }

    // ------------------------------------------------------------------ host approval mode

    @Test
    void approvalRequestsDoNotReserveTheCarAndOnlyOneCanBeApproved() throws Exception {
        Fixtures.Rental r = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "APPROVAL");
        TestUser a = register();
        TestUser b = register();
        Instant from = hoursFromNow(72);
        Instant to = from.plus(1, ChronoUnit.DAYS);
        String idA = bookOk(a, r, from, to);
        String idB = bookOk(b, r, from, to);              // both can ask for the same dates
        assertThat(bookingStatus(idA)).isEqualTo("PENDING");
        assertThat(bookingStatus(idB)).isEqualTo("PENDING");
        assertThat(blockingCount(r.listingId())).isZero();
        mvc.perform(get("/api/v1/rentals").param("city", city).param("from", from.toString()).param("to", to.toString())).andExpect(jsonPath("$.data[?(@.id=='" + r.listingId() + "')]").exists());

        mvc.perform(post("/api/v1/partner/bookings/" + idA + "/approve").header("Authorization", newPartner().bearer())).andExpect(status().isNotFound()); // someone else's car
        mvc.perform(post("/api/v1/partner/bookings/" + idA + "/approve").header("Authorization", partner.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PAYMENT_PENDING")).andExpect(jsonPath("$.data.holdExpiresAt").exists());
        mvc.perform(post("/api/v1/partner/bookings/" + idB + "/approve").header("Authorization", partner.bearer()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("VEHICLE_UNAVAILABLE"));
        assertThat(bookingStatus(idB)).isEqualTo("CANCELLED");
        assertThat(blockingCount(r.listingId())).isEqualTo(1);

        completeCheckout(a, idA);
        assertThat(pay(a, idA)).isEqualTo(200);
        assertThat(bookingStatus(idA)).isEqualTo("CONFIRMED");
    }

    @Test
    void hostCanDeclineARequestAndNobodyCanPayForAnUnapprovedOne() throws Exception {
        Fixtures.Rental r = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "APPROVAL");
        TestUser u = register();
        String id = bookOk(u, r, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, id);
        mvc.perform(postJson("/api/v1/payments/initiate", Map.of("bookingId", id)).header("Authorization", u.bearer())).andExpect(status().isConflict());
        mvc.perform(post("/api/v1/partner/bookings/" + id + "/reject").contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Not available that weekend\"}").header("Authorization", partner.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"));
        mvc.perform(get("/api/v1/bookings/" + id).header("Authorization", u.bearer())).andExpect(jsonPath("$.data.cancelReason").value("Not available that weekend"));
    }

    // ------------------------------------------------------------------ licence privacy

    @Test
    void licenceNumberIsEncryptedAtRestMaskedForTheRenterAndOnlyVisibleToTheHostAfterConfirmation() throws Exception {
        TestUser u = register();
        String id = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, id);
        String stored = jdbc.queryForObject("select licence_number_enc from rental_bookings where id = ?::uuid", String.class, id);
        assertThat(stored).doesNotContain("DL0420110012345").isNotBlank();

        String renterView = mvc.perform(get("/api/v1/bookings/" + id).header("Authorization", u.bearer())).andReturn().getResponse().getContentAsString();
        assertThat(renterView).doesNotContain("DL0420110012345").doesNotContain(stored);
        assertThat(JsonPath.<Boolean>read(renterView, "$.data.licenceProvided")).isTrue();

        mvc.perform(get("/api/v1/partner/bookings/" + id + "/licence").header("Authorization", partner.bearer())).andExpect(status().isForbidden()); // unpaid
        assertThat(pay(u, id)).isEqualTo(200);
        mvc.perform(get("/api/v1/partner/bookings/" + id + "/licence").header("Authorization", partner.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.licenceNumber").value("DL0420110012345")).andExpect(jsonPath("$.data.documentUrl").value(containsString("licences/")));
        mvc.perform(get("/api/v1/partner/bookings/" + id + "/licence").header("Authorization", newPartner().bearer())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/partner/bookings/" + id + "/licence").header("Authorization", u.bearer())).andExpect(status().isForbidden()); // renter has no partner role
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where action = 'LICENCE_VIEWED' and entity_id = ?", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void renterPhoneIsHiddenFromTheHostUntilConfirmed() throws Exception {
        Fixtures.Rental r = Fixtures.rental(jdbc, UUID.fromString(partner.id()), city, "APPROVAL");
        TestUser u = register();
        String id = bookOk(u, r, hoursFromNow(72), hoursFromNow(96));
        mvc.perform(get("/api/v1/partner/bookings").header("Authorization", partner.bearer()))
                .andExpect(jsonPath("$.data[?(@.id=='" + id + "')].renter.name").value(org.hamcrest.Matchers.hasItem("Test User")))
                .andExpect(jsonPath("$.data[?(@.id=='" + id + "')].renter.phone").value(not(org.hamcrest.Matchers.hasItem(u.phone()))));
    }

    @Test
    void licenceUploadRejectsFilesThatAreNotImagesOrPdfs() throws Exception {
        TestUser u = register();
        String id = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        String up = mvc.perform(postJson("/api/v1/bookings/" + id + "/licence/upload-url", Map.of("contentType", "image/png", "sizeBytes", 100)).header("Authorization", u.bearer())).andReturn().getResponse().getContentAsString();
        String key = JsonPath.read(up, "$.data.key");
        org.mockito.Mockito.when(storage.readPrefix(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(key), org.mockito.ArgumentMatchers.any(Integer.class))).thenReturn("MZ\u0090\u0000 not an image".getBytes());
        mvc.perform(postJson("/api/v1/bookings/" + id + "/licence/confirm", Map.of("key", key)).header("Authorization", u.bearer())).andExpect(status().isUnprocessableEntity());
        mvc.perform(postJson("/api/v1/bookings/" + id + "/licence/confirm", Map.of("key", "licences/" + UUID.randomUUID() + "/x.png")).header("Authorization", u.bearer())).andExpect(status().isForbidden());
        mvc.perform(postJson("/api/v1/bookings/" + id + "/licence/upload-url", Map.of("contentType", "text/html", "sizeBytes", 100)).header("Authorization", u.bearer())).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ pickup, return, earnings

    @Test
    void handoverAndReturnMoveTheBookingThroughActiveToCompletedAndFeedEarnings() throws Exception {
        TestUser u = register();
        String id = confirmedBooking(u, rental, hoursFromNow(72), hoursFromNow(96));
        mvc.perform(postJson("/api/v1/partner/bookings/" + id + "/handover", Map.of("odometer", 15000)).header("Authorization", partner.bearer()))
                .andExpect(status().isConflict()); // far too early
        jdbc.update("update rental_bookings set start_at = now() + interval '1 hour', end_at = now() + interval '25 hours' where id = ?::uuid", id);
        mvc.perform(postJson("/api/v1/partner/bookings/" + id + "/handover", Map.of("odometer", 15000)).header("Authorization", u.bearer())).andExpect(status().isForbidden());
        mvc.perform(postJson("/api/v1/partner/bookings/" + id + "/handover", Map.of("odometer", 15000)).header("Authorization", partner.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ACTIVE")).andExpect(jsonPath("$.data.odometerStart").value(15000));
        mvc.perform(post("/api/v1/bookings/" + id + "/cancel").header("Authorization", u.bearer())).andExpect(status().isConflict()); // too late to cancel
        mvc.perform(postJson("/api/v1/partner/bookings/" + id + "/return", Map.of("odometer", 14000)).header("Authorization", partner.bearer())).andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/partner/bookings/" + id + "/return", Map.of("odometer", 15420)).header("Authorization", partner.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("COMPLETED")).andExpect(jsonPath("$.data.odometerEnd").value(15420));

        // earnings = rental charge minus the platform fee (2000 - 200)
        mvc.perform(get("/api/v1/partner/dashboard").header("Authorization", partner.bearer()))
                .andExpect(jsonPath("$.data.completed").value(1)).andExpect(jsonPath("$.data.earningsCompleted").value(1800.0));
    }

    // ------------------------------------------------------------------ payments config

    @Test
    void paymentConfigDeclaresThatPaymentsAreSimulatedInDevelopment() throws Exception {
        mvc.perform(get("/api/v1/payments/config").header("Authorization", register().bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.simulated").value(true)).andExpect(jsonPath("$.data.gateway").value("DEV_SIMULATED"));
        mvc.perform(get("/api/v1/payments/config")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/bookings/" + UUID.randomUUID() + "/driver")).andExpect(status().isUnauthorized());
    }
}
