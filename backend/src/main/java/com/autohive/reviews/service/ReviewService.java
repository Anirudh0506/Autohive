package com.autohive.reviews.service;
import com.autohive.bookings.domain.BookingStatus;
import com.autohive.bookings.domain.RentalBooking;
import com.autohive.bookings.repo.RentalBookingRepository;
import com.autohive.common.audit.AuditService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.notifications.service.NotificationService;
import com.autohive.rentals.domain.RentalListing;
import com.autohive.rentals.repo.RentalListingRepository;
import com.autohive.reviews.domain.RentalReview;
import com.autohive.reviews.repo.RentalReviewRepository;
import com.autohive.users.domain.User;
import com.autohive.users.repo.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
/** Only a renter whose booking was completed can review it, once. The listing's average is recomputed under the listing lock. */
@Service
public class ReviewService {
    public record ReviewDto(UUID id, int rating, String comment, String reviewer, Instant createdAt) {}
    public record ReviewSummary(BigDecimal average, int count, List<ReviewDto> items) {}
    private final RentalReviewRepository reviews;
    private final RentalBookingRepository bookings;
    private final RentalListingRepository rentals;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AuditService audit;
    public ReviewService(RentalReviewRepository reviews, RentalBookingRepository bookings, RentalListingRepository rentals, UserRepository users,
                         NotificationService notifications, AuditService audit) {
        this.reviews = reviews;
        this.bookings = bookings;
        this.rentals = rentals;
        this.users = users;
        this.notifications = notifications;
        this.audit = audit;
    }
    @Transactional
    public ReviewDto create(UUID renterId, UUID bookingId, int rating, String comment) {
        RentalBooking b = bookings.findById(bookingId).filter(x -> x.getRenterId().equals(renterId)).orElseThrow(() -> AppException.notFound("Booking"));
        if (b.getStatus() != BookingStatus.COMPLETED) {
            throw new AppException(ErrorCode.INVALID_STATE, "You can review a rental once it has been completed");
        }
        if (rating < 1 || rating > 5) {
            throw AppException.fieldError("rating", "Choose a rating from 1 to 5");
        }
        RentalListing listing = rentals.lockById(b.getRentalListingId()).orElseThrow(() -> AppException.notFound("Rental"));
        if (reviews.findByBookingId(bookingId).isPresent()) {
            throw new AppException(ErrorCode.CONFLICT, "You have already reviewed this rental");
        }
        RentalReview r = new RentalReview();
        r.setBookingId(bookingId);
        r.setRentalListingId(listing.getId());
        r.setReviewerId(renterId);
        r.setRating((short) rating);
        r.setComment(comment == null || comment.isBlank() ? null : comment.trim());
        reviews.saveAndFlush(r);
        Object[] agg = reviews.aggregate(listing.getId()).get(0);
        listing.setReviewCount(((Number) agg[1]).intValue());
        listing.setRatingAvg(BigDecimal.valueOf(((Number) agg[0]).doubleValue()).setScale(2, RoundingMode.HALF_UP));
        audit.recordAs(renterId, "RENTAL_REVIEWED", "RentalReview", r.getId(), Map.of("rating", rating));
        notifications.notify(listing.getPartnerId(), "REVIEW_RECEIVED", "New review: " + rating + " out of 5", listing.getTitle() + " received a new review.", "/partner");
        return dto(r, name(renterId));
    }
    @Transactional(readOnly = true)
    public ReviewSummary forRental(UUID rentalId, int size) {
        RentalListing listing = rentals.findById(rentalId).orElseThrow(() -> AppException.notFound("Rental"));
        List<RentalReview> list = reviews.findByRentalListingIdOrderByCreatedAtDesc(rentalId, PageRequest.of(0, Math.min(Math.max(size, 1), 50)));
        Map<UUID, User> byId = users.findAllById(list.stream().map(RentalReview::getReviewerId).distinct().toList()).stream().collect(Collectors.toMap(User::getId, Function.identity()));
        return new ReviewSummary(listing.getRatingAvg(), listing.getReviewCount(), list.stream().map(r -> dto(r, shortName(byId.get(r.getReviewerId())))).toList());
    }
    @Transactional(readOnly = true)
    public ReviewDto mine(UUID renterId, UUID bookingId) {
        RentalBooking b = bookings.findById(bookingId).filter(x -> x.getRenterId().equals(renterId)).orElseThrow(() -> AppException.notFound("Booking"));
        return reviews.findByBookingId(b.getId()).map(r -> dto(r, name(renterId))).orElse(null);
    }
    private String name(UUID userId) {
        return shortName(users.findById(userId).orElse(null));
    }
    /** First name and last initial only, so reviews do not expose full names. */
    static String shortName(User u) {
        if (u == null || u.getProfile() == null || u.getProfile().getFullName() == null) {
            return "Renter";
        }
        String[] parts = u.getProfile().getFullName().trim().split("\\s+");
        return parts.length > 1 ? parts[0] + " " + parts[parts.length - 1].charAt(0) + "." : parts[0];
    }
    private static ReviewDto dto(RentalReview r, String reviewer) {
        return new ReviewDto(r.getId(), r.getRating(), r.getComment(), reviewer, r.getCreatedAt());
    }
}
