package com.autohive.rentals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.autohive.common.exception.AppException;
import com.autohive.config.BusinessRulesProperties;
import com.autohive.rentals.domain.RentalListing;
import com.autohive.rentals.dto.RentalDtos.QuoteDto;
import com.autohive.rentals.service.RentalPricing;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RentalPricingTest {

    private final BusinessRulesProperties rules = new BusinessRulesProperties(
            new BusinessRulesProperties.Rental("INR", BigDecimal.valueOf(18), BigDecimal.valueOf(10), 10, 120, List.of()),
            new BusinessRulesProperties.Resale(false, BigDecimal.ZERO, BigDecimal.ZERO, 2, 90));
    private final RentalPricing pricing = new RentalPricing(rules);
    private final Instant start = Instant.parse("2030-01-10T10:00:00Z");

    private RentalListing listing() {
        RentalListing l = new RentalListing();
        l.setDailyPrice(new BigDecimal("2000"));
        l.setHourlyPrice(new BigDecimal("150"));
        l.setWeeklyDiscountPct(new BigDecimal("10"));
        l.setSecurityDeposit(new BigDecimal("5000"));
        l.setKmAllowancePerDay(250);
        l.setExcessKmRate(new BigDecimal("9"));
        return l;
    }

    @Test
    void twoDaysAtTheDailyRatePlusFeeGstAndDeposit() {
        QuoteDto q = pricing.quote(listing(), start, start.plus(Duration.ofDays(2)));
        assertThat(q.days()).isEqualTo(2);
        assertThat(q.rentalCharge()).isEqualByComparingTo("4000.00");
        assertThat(q.platformFee()).isEqualByComparingTo("400.00");   // 10% of 4000
        assertThat(q.gstAmount()).isEqualByComparingTo("792.00");     // 18% of (4000 + 400)
        assertThat(q.depositAmount()).isEqualByComparingTo("5000.00"); // refundable, untaxed
        assertThat(q.totalAmount()).isEqualByComparingTo("10192.00");
        assertThat(q.kmAllowance()).isEqualTo(500);
        assertThat(q.pricingBasis()).isEqualTo("DAILY");
    }

    @Test
    void shortRentalsUseTheHourlyRateWhenItIsCheaperThanADay() {
        assertThat(pricing.quote(listing(), start, start.plus(Duration.ofHours(3))).rentalCharge()).isEqualByComparingTo("450.00");
        assertThat(pricing.quote(listing(), start, start.plus(Duration.ofHours(3))).pricingBasis()).isEqualTo("HOURLY");
        // 14 hours at 150 = 2100, which is more than one day, so the day rate applies
        QuoteDto q = pricing.quote(listing(), start, start.plus(Duration.ofHours(14)));
        assertThat(q.rentalCharge()).isEqualByComparingTo("2000.00");
        assertThat(q.pricingBasis()).isEqualTo("DAILY");
    }

    @Test
    void partialHoursRoundUpAndPartialDaysBillAsWholeDays() {
        assertThat(pricing.quote(listing(), start, start.plus(Duration.ofMinutes(61))).hours()).isEqualTo(2);
        QuoteDto q = pricing.quote(listing(), start, start.plus(Duration.ofHours(25)));
        assertThat(q.days()).isEqualTo(2);
        assertThat(q.rentalCharge()).isEqualByComparingTo("4000.00");
    }

    @Test
    void aWeekOrMoreGetsTheWeeklyDiscount() {
        QuoteDto q = pricing.quote(listing(), start, start.plus(Duration.ofDays(7)));
        assertThat(q.baseAmount()).isEqualByComparingTo("14000.00");
        assertThat(q.discountAmount()).isEqualByComparingTo("1400.00");
        assertThat(q.rentalCharge()).isEqualByComparingTo("12600.00");
        assertThat(q.pricingBasis()).isEqualTo("DAILY_WEEKLY_DISCOUNT");
        assertThat(pricing.quote(listing(), start, start.plus(Duration.ofDays(6))).discountAmount()).isEqualByComparingTo("0");
    }

    @Test
    void roundsMoneyToTwoDecimals() {
        RentalListing l = listing();
        l.setDailyPrice(new BigDecimal("1999.99"));
        l.setSecurityDeposit(new BigDecimal("0"));
        QuoteDto q = pricing.quote(l, start, start.plus(Duration.ofDays(1)));
        assertThat(q.platformFee().scale()).isEqualTo(2);
        assertThat(q.totalAmount()).isEqualByComparingTo(q.rentalCharge().add(q.platformFee()).add(q.gstAmount()));
    }

    @Test
    void windowRulesAreEnforced() {
        RentalListing l = listing();
        l.setMinDurationHours(4);
        l.setMaxDurationDays(30);
        l.setMinNoticeHours(2);
        Instant now = start.minus(Duration.ofHours(3));
        pricing.validateWindow(l, start, start.plus(Duration.ofHours(5)), now); // fine
        assertThatThrownBy(() -> pricing.validateWindow(l, start, start.plus(Duration.ofHours(2)), now)).isInstanceOf(AppException.class).hasMessageContaining("check the rental dates");
        assertThatThrownBy(() -> pricing.validateWindow(l, start, start.minusSeconds(1), now)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> pricing.validateWindow(l, start, start.plus(Duration.ofDays(31)), now)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> pricing.validateWindow(l, now.plus(Duration.ofHours(1)), now.plus(Duration.ofHours(8)), now)).isInstanceOf(AppException.class); // too little notice
        assertThatThrownBy(() -> pricing.validateWindow(l, now.plus(Duration.ofDays(200)), now.plus(Duration.ofDays(201)), now)).isInstanceOf(AppException.class);
    }

    @Test
    void refundTiersFollowTheConfiguredPolicy() {
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        assertThat(pricing.refundPercent(now, now.plus(Duration.ofHours(72)))).isEqualByComparingTo("100");
        assertThat(pricing.refundPercent(now, now.plus(Duration.ofHours(48)))).isEqualByComparingTo("100");
        assertThat(pricing.refundPercent(now, now.plus(Duration.ofHours(47)))).isEqualByComparingTo("50");
        assertThat(pricing.refundPercent(now, now.plus(Duration.ofHours(23)))).isEqualByComparingTo("0");
        assertThat(pricing.refundPercent(now, now.minus(Duration.ofHours(1)))).isEqualByComparingTo("0");
    }
}
