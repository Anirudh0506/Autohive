package com.autohive.rentals.repo;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Range queries over blackout periods and bookings. These use PostgreSQL's tstzrange overlap operator (&&), which the
 * GiST exclusion constraints also use, so the search sees exactly what the database will enforce.
 */
@Repository
public class AvailabilityStore {

    public record Range(UUID id, Instant from, Instant to, String reason, String note) {}

    private final JdbcTemplate jdbc;

    public AvailabilityStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Timestamp ts(Instant i) {
        return Timestamp.from(i);
    }

    /** Listings that cannot be rented for the whole window (blackout, live booking, or an unexpired payment hold). */
    public Set<UUID> unavailableListingIds(Instant from, Instant to, Instant now) {
        return jdbc.query("""
                select rental_listing_id from rental_availability where period && tstzrange(?, ?, '[)')
                union
                select rental_listing_id from rental_bookings
                 where period && tstzrange(?, ?, '[)')
                   and (status in ('CONFIRMED', 'ACTIVE') or (status = 'PAYMENT_PENDING' and hold_expires_at > ?))
                """, (rs, i) -> (UUID) rs.getObject(1), ts(from), ts(to), ts(from), ts(to), ts(now)).stream().collect(Collectors.toSet());
    }

    public boolean blackoutOverlaps(UUID listingId, Instant from, Instant to) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from rental_availability where rental_listing_id = ? and period && tstzrange(?, ?, '[)'))",
                Boolean.class, listingId, ts(from), ts(to)));
    }

    /** Is there a booking that blocks this window? Excludes one booking id (the one being confirmed). */
    public boolean blockingBookingOverlaps(UUID listingId, Instant from, Instant to, Instant now, UUID excludeBookingId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from rental_bookings
                 where rental_listing_id = ? and period && tstzrange(?, ?, '[)') and id <> ?
                   and (status in ('CONFIRMED', 'ACTIVE') or (status = 'PAYMENT_PENDING' and hold_expires_at > ?)))
                """, Boolean.class, listingId, ts(from), ts(to), excludeBookingId, ts(now)));
    }

    /** Unavailable ranges for a calendar. No renter information is included. */
    public List<Range> unavailableRanges(UUID listingId, Instant from, Instant to, Instant now) {
        return jdbc.query("""
                select id, lower(period) as f, upper(period) as t, 'BLACKOUT' as reason, note from rental_availability
                 where rental_listing_id = ? and period && tstzrange(?, ?, '[)')
                union all
                select id, start_at, end_at, 'BOOKED', null from rental_bookings
                 where rental_listing_id = ? and period && tstzrange(?, ?, '[)')
                   and (status in ('CONFIRMED', 'ACTIVE') or (status = 'PAYMENT_PENDING' and hold_expires_at > ?))
                 order by 2
                """, (rs, i) -> new Range((UUID) rs.getObject(1), rs.getTimestamp(2).toInstant(), rs.getTimestamp(3).toInstant(), rs.getString(4), rs.getString(5)),
                listingId, ts(from), ts(to), listingId, ts(from), ts(to), ts(now));
    }

    public List<Range> blackouts(UUID listingId) {
        return jdbc.query("select id, lower(period), upper(period), reason, note from rental_availability where rental_listing_id = ? order by lower(period)",
                (rs, i) -> new Range((UUID) rs.getObject(1), rs.getTimestamp(2).toInstant(), rs.getTimestamp(3).toInstant(), rs.getString(4), rs.getString(5)), listingId);
    }

    public UUID addBlackout(UUID listingId, Instant from, Instant to, String reason, String note) {
        return jdbc.queryForObject("insert into rental_availability (rental_listing_id, period, reason, note) values (?, tstzrange(?, ?, '[)'), ?, ?) returning id",
                UUID.class, listingId, ts(from), ts(to), reason, note);
    }

    public int deleteBlackout(UUID listingId, UUID blackoutId) {
        return jdbc.update("delete from rental_availability where id = ? and rental_listing_id = ?", blackoutId, listingId);
    }

    /** Releases payment holds whose time has run out. Returns how many were expired. */
    public int expireHolds(Instant now) {
        return jdbc.update("update rental_bookings set status = 'EXPIRED', updated_at = now() where status = 'PAYMENT_PENDING' and hold_expires_at <= ?", ts(now));
    }

    public int expireHoldsFor(UUID listingId, Instant now) {
        return jdbc.update("update rental_bookings set status = 'EXPIRED', updated_at = now() where rental_listing_id = ? and status = 'PAYMENT_PENDING' and hold_expires_at <= ?",
                listingId, ts(now));
    }

    @SuppressWarnings("unused")
    private static Collection<?> unused() {
        return List.of();
    }
}
