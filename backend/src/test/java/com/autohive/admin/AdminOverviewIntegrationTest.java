package com.autohive.admin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.autohive.support.RentalTestBase;
import org.junit.jupiter.api.Test;
class AdminOverviewIntegrationTest extends RentalTestBase {
    @Test
    void onlyAdminsCanSeeTheOverview() throws Exception {
        mvc.perform(get("/api/v1/admin/overview")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", register().bearer())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", partner.bearer())).andExpect(status().isForbidden());
    }
    @Test
    void countsReflectRealBookingsAndFlagSimulatedMoney() throws Exception {
        // The test database is shared by the whole suite, so compare against a snapshot instead of absolute numbers.
        String before = mvc.perform(get("/api/v1/admin/overview").header("Authorization", admin.bearer())).andReturn().getResponse().getContentAsString();
        int confirmedBefore = com.jayway.jsonpath.JsonPath.<Number>read(before, "$.data.bookings.CONFIRMED") == null ? 0 : com.jayway.jsonpath.JsonPath.<Number>read(before, "$.data.bookings.CONFIRMED").intValue();
        int paidBefore = com.jayway.jsonpath.JsonPath.<Number>read(before, "$.data.money.paidBookings").intValue();
        TestUser renter = register();
        confirmedBooking(renter, rental, hoursFromNow(72), hoursFromNow(96));
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookings.CONFIRMED").value(confirmedBefore + 1))
                .andExpect(jsonPath("$.data.money.paidBookings").value(paidBefore + 1))
                .andExpect(jsonPath("$.data.money.collected").value(org.hamcrest.Matchers.greaterThan(0.0)))
                                .andExpect(jsonPath("$.data.money.netHeld").value(org.hamcrest.Matchers.greaterThan(0.0)))
                .andExpect(jsonPath("$.data.money.simulated").value(true))
                .andExpect(jsonPath("$.data.bookingsPerDay.length()").value(14))
                .andExpect(jsonPath("$.data.users.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
    }
}
