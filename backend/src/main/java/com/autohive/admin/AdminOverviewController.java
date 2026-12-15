package com.autohive.admin;
import com.autohive.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
/**
 * Read-only platform numbers for admins. Demo accounts and demo listings are excluded so seed data never inflates the figures.
 * Money is flagged {@code simulated} whenever any payment came from the development gateway.
 */
@Tag(name = "Admin: overview")
@RestController
@RequestMapping("/api/v1/admin/overview")
public class AdminOverviewController {
    public record DayCount(LocalDate date, long count) {}
    public record Overview(Map<String, Long> users, Map<String, Long> saleListings, Map<String, Long> rentalListings, Map<String, Long> bookings,
                           Map<String, Object> money, Map<String, Long> needsAttention, List<DayCount> bookingsPerDay) {}
    private final JdbcTemplate jdbc;
    public AdminOverviewController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }
    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<Overview> overview() {
        Map<String, Long> users = new LinkedHashMap<>();
        users.put("total", count("select count(*) from users where is_demo = false"));
        users.put("last7Days", count("select count(*) from users where is_demo = false and created_at > now() - interval '7 days'"));
        users.put("sellers", count("select count(distinct ur.user_id) from user_roles ur join users u on u.id = ur.user_id where u.is_demo = false and ur.role = 'SELLER'"));
        users.put("rentalPartners", count("select count(distinct ur.user_id) from user_roles ur join users u on u.id = ur.user_id where u.is_demo = false and ur.role = 'RENTAL_PARTNER'"));
        Map<String, Long> sale = grouped("select status, count(*) from sale_listings where is_demo = false and deleted_at is null group by status");
        Map<String, Long> rentals = grouped("select status, count(*) from rental_listings where is_demo = false and deleted_at is null group by status");
        Map<String, Long> bookings = grouped("select status, count(*) from rental_bookings group by status");
        Map<String, Object> money = new LinkedHashMap<>();
        Map<String, Object> kept = jdbc.queryForMap("""
                select coalesce(sum(platform_fee), 0) as fee, count(*) as n
                from rental_bookings where status in ('CONFIRMED', 'ACTIVE', 'COMPLETED')""");
        BigDecimal collected = jdbc.queryForObject("select coalesce(sum(amount), 0) from payments where status in ('SUCCEEDED', 'REFUNDED', 'PARTIALLY_REFUNDED')", BigDecimal.class);
        BigDecimal refunded = jdbc.queryForObject("select coalesce(sum(amount), 0) from refunds where status = 'SUCCEEDED'", BigDecimal.class);
        boolean simulated = count("select count(*) from payments where gateway = 'DEV_SIMULATED'") > 0;
        money.put("collected", collected);
        money.put("refunded", refunded);
        money.put("netHeld", collected.subtract(refunded));
        money.put("platformFees", kept.get("fee"));
        money.put("paidBookings", ((Number) kept.get("n")).longValue());
        money.put("simulated", simulated);
        Map<String, Long> attention = new LinkedHashMap<>();
        attention.put("saleListingsToReview", sale.getOrDefault("PENDING_REVIEW", 0L));
        attention.put("rentalsToVerify", rentals.getOrDefault("PENDING_VERIFICATION", 0L));
        attention.put("partnerApplications", count("select count(*) from user_profiles where partner_status = 'PENDING'"));
        attention.put("hostRequestsWaiting", bookings.getOrDefault("PENDING", 0L));
        List<DayCount> perDay = new ArrayList<>();
        Map<LocalDate, Long> byDay = new LinkedHashMap<>();
        jdbc.query("select (created_at at time zone 'UTC')::date d, count(*) c from rental_bookings where created_at > now() - interval '14 days' group by d",
                rs -> { byDay.put(rs.getDate("d").toLocalDate(), rs.getLong("c")); });
        LocalDate today = LocalDate.now(java.time.ZoneOffset.UTC);
        for (int i = 13; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            perDay.add(new DayCount(d, byDay.getOrDefault(d, 0L)));
        }
        return ApiResponse.ok(new Overview(users, sale, rentals, bookings, money, attention, perDay));
    }
    private long count(String sql) {
        Long n = jdbc.queryForObject(sql, Long.class);
        return n == null ? 0 : n;
    }
    private Map<String, Long> grouped(String sql) {
        Map<String, Long> out = new LinkedHashMap<>();
        jdbc.query(sql, rs -> { out.put(rs.getString(1), rs.getLong(2)); });
        return out;
    }
}
