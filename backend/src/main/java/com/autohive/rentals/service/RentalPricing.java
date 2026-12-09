package com.autohive.rentals.service;

import com.autohive.common.api.ApiError.FieldIssue;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.config.BusinessRulesProperties;
import com.autohive.rentals.domain.RentalListing;
import com.autohive.rentals.dto.RentalDtos.QuoteDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Computes rental prices and validates rental windows. All money is BigDecimal with 2 decimals (HALF_UP).
 *
 * <p>Pricing rules (development assumptions, see docs/business-rules.md):
 * <ul>
 *   <li>Under 24 hours, an hourly price is used when it is cheaper than one day. Otherwise whole 24-hour blocks at the daily price.</li>
 *   <li>A weekly discount applies from 7 days.</li>
 *   <li>Platform fee is a percentage of the rental charge. GST applies to (rental charge + platform fee).</li>
 *   <li>The security deposit is refundable, added separately and not taxed.</li>
 * </ul>
 */
@Component
public class RentalPricing {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private final BusinessRulesProperties rules;

    public RentalPricing(BusinessRulesProperties rules) {
        this.rules = rules;
    }

    public QuoteDto quote(RentalListing l, Instant start, Instant end) {
        long minutes = Duration.between(start, end).toMinutes();
        long hours = Math.max(1, (minutes + 59) / 60);
        long days = Math.max(1, (hours + 23) / 24);

        BigDecimal daily = l.getDailyPrice();
        BigDecimal base;
        String basis;
        if (hours < 24 && l.getHourlyPrice() != null && l.getHourlyPrice().multiply(BigDecimal.valueOf(hours)).compareTo(daily) < 0) {
            base = l.getHourlyPrice().multiply(BigDecimal.valueOf(hours));
            basis = "HOURLY";
        } else {
            base = daily.multiply(BigDecimal.valueOf(days));
            basis = "DAILY";
        }
        base = money(base);
        BigDecimal discount = BigDecimal.ZERO;
        if (days >= 7 && l.getWeeklyDiscountPct().signum() > 0) {
            discount = money(base.multiply(l.getWeeklyDiscountPct()).divide(HUNDRED, 4, RoundingMode.HALF_UP));
            basis = "DAILY_WEEKLY_DISCOUNT";
        }
        BigDecimal charge = base.subtract(discount);
        var r = rules.rental();
        BigDecimal fee = money(charge.multiply(r.platformFeePercent()).divide(HUNDRED, 4, RoundingMode.HALF_UP));
        BigDecimal gst = money(charge.add(fee).multiply(r.gstRatePercent()).divide(HUNDRED, 4, RoundingMode.HALF_UP));
        BigDecimal deposit = money(l.getSecurityDeposit());
        BigDecimal total = charge.add(fee).add(gst).add(deposit);
        return new QuoteDto(start, end, hours, days, basis, base, discount, charge, fee, gst, deposit, total, (int) (l.getKmAllowancePerDay() * days),
                l.getExcessKmRate(), r.gstRatePercent(), r.platformFeePercent());
    }

    /** Throws a 400 with field errors if the window breaks the listing's rules. */
    public void validateWindow(RentalListing l, Instant start, Instant end, Instant now) {
        List<FieldIssue> problems = new ArrayList<>();
        if (start == null || end == null) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Choose pickup and return times");
        }
        if (!end.isAfter(start)) {
            problems.add(new FieldIssue("endAt", "Return time must be after pickup time"));
        } else {
            long hours = Duration.between(start, end).toMinutes() / 60;
            if (Duration.between(start, end).toMinutes() < l.getMinDurationHours() * 60L) {
                problems.add(new FieldIssue("endAt", "Minimum rental is " + l.getMinDurationHours() + " hours"));
            }
            if (hours > l.getMaxDurationDays() * 24L) {
                problems.add(new FieldIssue("endAt", "Maximum rental is " + l.getMaxDurationDays() + " days"));
            }
        }
        if (start.isBefore(now.plus(Duration.ofHours(l.getMinNoticeHours())))) {
            problems.add(new FieldIssue("startAt", "Pickup must be at least " + l.getMinNoticeHours() + " hours from now"));
        }
        if (start.isAfter(now.plus(Duration.ofDays(180)))) {
            problems.add(new FieldIssue("startAt", "Bookings open up to 180 days ahead"));
        }
        if (!problems.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Please check the rental dates", problems);
        }
    }

    /** Refund for cancelling a paid booking: tiered % of the rental charge (fee and GST included), deposit refunded in full. */
    public BigDecimal refundPercent(Instant now, Instant start) {
        long hours = Duration.between(now, start).toHours();
        return rules.rental().refundPercentFor(Math.max(hours, 0));
    }

    public static BigDecimal money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
