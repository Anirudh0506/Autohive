package com.autohive.insights;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
/**
 * A price hint for sellers, taken from asking prices of comparable ACTIVE listings on this site (same model, manufacture year within two
 * years). It is a statistic, not a valuation: asking prices are not sale prices, and condition, variant and kilometres are not adjusted for.
 * Below {@value #MIN_COMPARABLES} comparables it says nothing rather than guessing. Demo listings count only when explicitly enabled (dev).
 */
@Service
public class PriceInsightService {
    static final int MIN_COMPARABLES = 3;
    public record PriceHint(boolean available, int comparables, BigDecimal low, BigDecimal median, BigDecimal high, boolean basedOnDemoData, String note) {}
    private final JdbcTemplate jdbc;
    private final boolean includeDemo;
    public PriceInsightService(JdbcTemplate jdbc, @Value("${autohive.insights.include-demo:false}") boolean includeDemo) {
        this.jdbc = jdbc;
        this.includeDemo = includeDemo;
    }
    @Transactional(readOnly = true)
    public PriceHint hint(UUID userId, UUID modelId, int year) {
        var row = jdbc.queryForMap("""
                select count(*) as n,
                       percentile_cont(0.25) within group (order by l.asking_price) as p25,
                       percentile_cont(0.5)  within group (order by l.asking_price) as p50,
                       percentile_cont(0.75) within group (order by l.asking_price) as p75,
                       coalesce(bool_or(l.is_demo), false) as any_demo
                from sale_listings l
                join vehicles v on v.id = l.vehicle_id
                join vehicle_variants va on va.id = v.variant_id
                where l.status = 'ACTIVE' and l.deleted_at is null and l.seller_id <> ?
                  and va.model_id = ? and v.manufacture_year between ? and ?
                  and (? or l.is_demo = false)""", userId, modelId, year - 2, year + 2, includeDemo);
        int n = ((Number) row.get("n")).intValue();
        if (n < MIN_COMPARABLES) {
            return new PriceHint(false, n, null, null, null, false,
                    "Not enough similar cars on AutoHive yet to suggest a price. Check similar listings on the Buy page.");
        }
        boolean demo = Boolean.TRUE.equals(row.get("any_demo"));
        return new PriceHint(true, n, round(row.get("p25")), round(row.get("p50")), round(row.get("p75")), demo,
                "Asking prices of " + n + " similar cars (same model, within 2 years) on AutoHive. This is not a valuation: condition, variant and kilometres are not adjusted for."
                        + (demo ? " Includes demo listings." : ""));
    }
    /** Rounded to the nearest ₹1,000 so the hint does not look more precise than it is. */
    private static BigDecimal round(Object v) {
        return BigDecimal.valueOf(((Number) v).doubleValue()).divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(1000));
    }
}
