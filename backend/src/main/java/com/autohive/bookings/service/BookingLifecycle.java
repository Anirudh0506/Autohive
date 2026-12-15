package com.autohive.bookings.service;

import com.autohive.bookings.domain.BookingStatus;
import com.autohive.bookings.domain.RentalBooking;
import com.autohive.bookings.repo.RentalBookingRepository;
import com.autohive.common.exception.AppException;
import com.autohive.rentals.repo.AvailabilityStore;
import com.autohive.rentals.repo.RentalListingRepository;
import com.autohive.notifications.service.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Booking transitions that the payments module needs, kept apart so payments and bookings do not depend on each other in a cycle. */
@Service
public class BookingLifecycle {

    public enum PaidOutcome { CONFIRMED, ALREADY_CONFIRMED, UNAVAILABLE }

    private final RentalBookingRepository bookings;
    private final RentalListingRepository rentals;
    private final AvailabilityStore availability;
    private final NotificationService notifications;
    private final Clock clock;

    public BookingLifecycle(RentalBookingRepository bookings, RentalListingRepository rentals, AvailabilityStore availability, NotificationService notifications, Clock clock) {
        this.bookings = bookings;
        this.rentals = rentals;
        this.availability = availability;
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * Called after a payment has been verified on the backend. Locks the vehicle first (same order as every other booking write, so
     * no deadlocks), then confirms the booking. If the hold lapsed, the booking is revived only when nobody else took the dates.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public PaidOutcome confirmPaid(UUID bookingId) {
        RentalBooking probe = bookings.findById(bookingId).orElseThrow(() -> AppException.notFound("Booking"));
        rentals.lockById(probe.getRentalListingId()).orElseThrow(() -> AppException.notFound("Rental"));
        RentalBooking b = bookings.lockById(bookingId).orElseThrow(() -> AppException.notFound("Booking"));
        Instant now = clock.instant();

        switch (b.getStatus()) {
            case CONFIRMED, ACTIVE, COMPLETED:
                return PaidOutcome.ALREADY_CONFIRMED;
            case PAYMENT_PENDING:
                if (b.getHoldExpiresAt() != null && b.getHoldExpiresAt().isAfter(now)) {
                    confirm(b, now);
                    return PaidOutcome.CONFIRMED;
                }
                return revive(b, now);
            case EXPIRED:
                return revive(b, now);
            default:
                return PaidOutcome.UNAVAILABLE; // cancelled or still awaiting host approval: cannot take a payment
        }
    }

    private PaidOutcome revive(RentalBooking b, Instant now) {
        boolean taken = availability.blockingBookingOverlaps(b.getRentalListingId(), b.getStartAt(), b.getEndAt(), now, b.getId())
                || availability.blackoutOverlaps(b.getRentalListingId(), b.getStartAt(), b.getEndAt())
                || b.getStartAt().isBefore(now);
        if (taken) {
            b.setStatus(BookingStatus.EXPIRED);
            return PaidOutcome.UNAVAILABLE;
        }
        confirm(b, now);
        return PaidOutcome.CONFIRMED;
    }

    private void confirm(RentalBooking b, Instant now) {
        b.setStatus(BookingStatus.CONFIRMED);
        b.setHoldExpiresAt(null);
        b.setConfirmedAt(now);
        bookings.saveAndFlush(b); // surfaces the exclusion constraint immediately if the checks above were somehow bypassed
        var listing = rentals.findById(b.getRentalListingId()).orElseThrow();
        notifications.notify(b.getRenterId(), "BOOKING_CONFIRMED", "Booking confirmed", "Your " + listing.getTitle() + " is booked. Reference " + b.getBookingRef() + ".", "/account/bookings/" + b.getId());
        notifications.notify(listing.getPartnerId(), "BOOKING_CONFIRMED", "New confirmed booking", "Booking " + b.getBookingRef() + " for " + listing.getTitle() + " is paid and confirmed.", "/partner");
    }
}
