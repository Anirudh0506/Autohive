package com.autohive.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Configurable commercial assumptions, kept separately for rentals and resale.
 *
 * <p>These are development assumptions. Tax rates and refund tiers require business and legal validation before
 * production use. See docs/business-rules.md.
 */
@Validated
@ConfigurationProperties(prefix = "autohive.business-rules")
public record BusinessRulesProperties(@Valid @DefaultValue Rental rental, @Valid @DefaultValue Resale resale) {

    public record Rental(
            @DefaultValue("INR") String currency,
            @DecimalMin("0") @DecimalMax("100") @DefaultValue("18") BigDecimal gstRatePercent,
            @DecimalMin("0") @DecimalMax("100") @DefaultValue("10") BigDecimal platformFeePercent,
            @Min(1) @Max(120) @DefaultValue("10") int bookingHoldMinutes,
            @Min(5) @Max(1440) @DefaultValue("120") int approvalPaymentWindowMinutes,
            @NotEmpty @Valid List<CancellationTier> cancellationTiers) {

        public Rental {
            if (cancellationTiers == null || cancellationTiers.isEmpty()) {
                cancellationTiers = List.of(
                        new CancellationTier(48, BigDecimal.valueOf(100)),
                        new CancellationTier(24, BigDecimal.valueOf(50)),
                        new CancellationTier(0, BigDecimal.ZERO));
            }
            // Evaluate the strictest-notice tier first.
            cancellationTiers = cancellationTiers.stream()
                    .sorted(Comparator.comparingInt(CancellationTier::minHoursBeforePickup).reversed())
                    .toList();
        }

        /** Refund percentage for a cancellation made {@code hoursBeforePickup} hours before pickup. */
        public BigDecimal refundPercentFor(long hoursBeforePickup) {
            return cancellationTiers.stream()
                    .filter(t -> hoursBeforePickup >= t.minHoursBeforePickup())
                    .findFirst()
                    .map(CancellationTier::refundPercent)
                    .orElse(BigDecimal.ZERO);
        }
    }

    public record CancellationTier(
            @Min(0) int minHoursBeforePickup, @DecimalMin("0") @DecimalMax("100") BigDecimal refundPercent) {}

    /** Resale is enquiry and test-drive based in v1. No purchase amount is processed by the platform. */
    public record Resale(
            @DefaultValue("false") boolean purchasePaymentsEnabled,
            @DecimalMin("0") @DecimalMax("100") @DefaultValue("0") BigDecimal gstRatePercent,
            @DecimalMin("0") @DecimalMax("100") @DefaultValue("0") BigDecimal platformFeePercent,
            @Min(0) @DefaultValue("2") int testDriveMinNoticeHours,
            @Min(1) @DefaultValue("90") int listingExpiryDays) {}
}
