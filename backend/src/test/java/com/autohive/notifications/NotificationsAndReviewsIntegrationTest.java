package com.autohive.notifications;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.autohive.support.RentalTestBase;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import org.junit.jupiter.api.Test;
class NotificationsAndReviewsIntegrationTest extends RentalTestBase {
    private int unread(TestUser u) throws Exception {
        String res = mvc.perform(get("/api/v1/notifications/unread-count").header("Authorization", u.bearer())).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(res, "$.data.unread")).intValue();
    }
    private void complete(String bookingId) throws Exception {
        jdbc.update("update rental_bookings set start_at = now() + interval '1 hour', end_at = now() + interval '25 hours' where id = ?::uuid", bookingId);
        mvc.perform(postJson("/api/v1/partner/bookings/" + bookingId + "/handover", Map.of("odometer", 100)).header("Authorization", partner.bearer())).andExpect(status().isOk());
        mvc.perform(postJson("/api/v1/partner/bookings/" + bookingId + "/return", Map.of("odometer", 250)).header("Authorization", partner.bearer())).andExpect(status().isOk());
    }
    @Test
    void confirmingABookingNotifiesTheRenterAndThePartnerAndNobodyElse() throws Exception {
        TestUser renter = register();
        TestUser stranger = register();
        confirmedBooking(renter, rental, hoursFromNow(72), hoursFromNow(96));
        mvc.perform(get("/api/v1/notifications").header("Authorization", renter.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].type").value("BOOKING_CONFIRMED")).andExpect(jsonPath("$.data.unread").value(1));
        org.assertj.core.api.Assertions.assertThat(unread(partner)).isGreaterThanOrEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(unread(stranger)).isZero();
    }
    @Test
    void notificationsCanBeReadOnlyByTheirOwner() throws Exception {
        TestUser renter = register();
        TestUser other = register();
        confirmedBooking(renter, rental, hoursFromNow(72), hoursFromNow(96));
        String id = JsonPath.read(mvc.perform(get("/api/v1/notifications").header("Authorization", renter.bearer())).andReturn().getResponse().getContentAsString(), "$.data.items[0].id");
        mvc.perform(post("/api/v1/notifications/" + id + "/read").header("Authorization", other.bearer())).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/notifications/" + id + "/read").header("Authorization", renter.bearer())).andExpect(status().isNoContent());
        org.assertj.core.api.Assertions.assertThat(unread(renter)).isZero();
        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
    }
    @Test
    void hostDecisionsAndRentalApprovalReachTheRightPerson() throws Exception {
        TestUser renter = register();
        jdbc.update("update rental_listings set booking_mode = 'APPROVAL' where id = ?", rental.listingId());
        String id = bookOk(renter, rental, hoursFromNow(72), hoursFromNow(96));
        mvc.perform(get("/api/v1/notifications").header("Authorization", partner.bearer())).andExpect(jsonPath("$.data.items[0].type").value("BOOKING_REQUESTED"));
        mvc.perform(post("/api/v1/partner/bookings/" + id + "/approve").header("Authorization", partner.bearer())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/notifications").header("Authorization", renter.bearer())).andExpect(jsonPath("$.data.items[0].type").value("BOOKING_APPROVED"));
    }
    @Test
    void onlyACompletedBookingCanBeReviewedAndOnlyOnceAndTheAverageIsKept() throws Exception {
        TestUser renter = register();
        String id = confirmedBooking(renter, rental, hoursFromNow(72), hoursFromNow(96));
        mvc.perform(postJson("/api/v1/bookings/" + id + "/review", Map.of("rating", 5, "comment", "Great")).header("Authorization", renter.bearer())).andExpect(status().isConflict());
        complete(id);
        mvc.perform(postJson("/api/v1/bookings/" + id + "/review", Map.of("rating", 6)).header("Authorization", renter.bearer())).andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/bookings/" + id + "/review", Map.of("rating", 4, "comment", "Clean car, easy pickup")).header("Authorization", register().bearer())).andExpect(status().isNotFound());
        mvc.perform(postJson("/api/v1/bookings/" + id + "/review", Map.of("rating", 4, "comment", "Clean car, easy pickup")).header("Authorization", renter.bearer()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.rating").value(4));
        mvc.perform(postJson("/api/v1/bookings/" + id + "/review", Map.of("rating", 5)).header("Authorization", renter.bearer())).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/rentals/" + rental.listingId() + "/reviews"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(1)).andExpect(jsonPath("$.data.average").value(4.0))
                .andExpect(jsonPath("$.data.items[0].comment").value("Clean car, easy pickup"));
        mvc.perform(get("/api/v1/rentals/" + rental.listingId())).andExpect(jsonPath("$.data.summary.reviewCount").value(1)).andExpect(jsonPath("$.data.summary.ratingAvg").value(4.0));
    }
}
