package com.autohive.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import com.autohive.support.IntegrationTestBase;

/** Verifies the externalised development assumptions bind correctly and the refund tiers behave at boundaries. */
class BusinessRulesPropertiesTest extends IntegrationTestBase {

    @Autowired BusinessRulesProperties rules;

    @Test
    void defaultsMatchAgreedDevelopmentAssumptions() {
        var rental = rules.rental();
        assertThat(rental.gstRatePercent()).isEqualByComparingTo("18");
        assertThat(rental.platformFeePercent()).isEqualByComparingTo("10");
        assertThat(rental.bookingHoldMinutes()).isEqualTo(10);
        assertThat(rules.resale().purchasePaymentsEnabled()).isFalse();
        assertThat(rules.resale().gstRatePercent()).isEqualByComparingTo("0");
    }

    @Test
    void refundTiersApplyAtBoundaries() {
        var rental = rules.rental();
        assertThat(rental.refundPercentFor(100)).isEqualByComparingTo("100");
        assertThat(rental.refundPercentFor(48)).isEqualByComparingTo("100");
        assertThat(rental.refundPercentFor(47)).isEqualByComparingTo("50");
        assertThat(rental.refundPercentFor(24)).isEqualByComparingTo("50");
        assertThat(rental.refundPercentFor(23)).isEqualByComparingTo("0");
        assertThat(rental.refundPercentFor(0)).isEqualByComparingTo("0");
    }

    @Test
    void tiersAreSortedRegardlessOfConfigurationOrder() {
        var rental = new BusinessRulesProperties.Rental(
                "INR",
                BigDecimal.valueOf(18),
                BigDecimal.valueOf(10),
                10,
                120,
                List.of(
                        new BusinessRulesProperties.CancellationTier(0, BigDecimal.ZERO),
                        new BusinessRulesProperties.CancellationTier(72, BigDecimal.valueOf(100)),
                        new BusinessRulesProperties.CancellationTier(12, BigDecimal.valueOf(25))));
        assertThat(rental.refundPercentFor(80)).isEqualByComparingTo("100");
        assertThat(rental.refundPercentFor(13)).isEqualByComparingTo("25");
        assertThat(rental.refundPercentFor(5)).isEqualByComparingTo("0");
    }
}
