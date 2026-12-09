package com.autohive.bookings.repo;

import com.autohive.bookings.domain.BookingStatus;
import com.autohive.bookings.domain.RentalBooking;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RentalBookingRepository extends JpaRepository<RentalBooking, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from RentalBooking b where b.id = :id")
    Optional<RentalBooking> lockById(UUID id);

    List<RentalBooking> findByRenterIdOrderByStartAtDesc(UUID renterId);

    long countByRenterIdAndStatusIn(UUID renterId, Collection<BookingStatus> statuses);

    @Query("select b from RentalBooking b where b.renterId = :renterId and b.rentalListingId = :listingId and b.startAt = :start and b.endAt = :end and b.status in :statuses")
    List<RentalBooking> findOpenDuplicate(UUID renterId, UUID listingId, Instant start, Instant end, Collection<BookingStatus> statuses);

    @Query("select b from RentalBooking b where b.rentalListingId in (select r.id from RentalListing r where r.partnerId = :partnerId) order by b.startAt desc")
    List<RentalBooking> findForPartner(UUID partnerId);

    @Query("select coalesce(sum(b.baseAmount), 0) from RentalBooking b where b.status = :status and b.rentalListingId in (select r.id from RentalListing r where r.partnerId = :partnerId)")
    BigDecimal sumRentalChargeForPartner(UUID partnerId, BookingStatus status);

    @Query("select coalesce(sum(b.platformFee), 0) from RentalBooking b where b.status = :status and b.rentalListingId in (select r.id from RentalListing r where r.partnerId = :partnerId)")
    BigDecimal sumPlatformFeeForPartner(UUID partnerId, BookingStatus status);

    @Query("select count(b) from RentalBooking b where b.status = :status and b.rentalListingId in (select r.id from RentalListing r where r.partnerId = :partnerId)")
    long countForPartner(UUID partnerId, BookingStatus status);
}
