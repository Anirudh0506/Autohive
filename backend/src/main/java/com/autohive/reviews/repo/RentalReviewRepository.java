package com.autohive.reviews.repo;
import com.autohive.reviews.domain.RentalReview;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
public interface RentalReviewRepository extends JpaRepository<RentalReview, UUID> {
    Optional<RentalReview> findByBookingId(UUID bookingId);
    List<RentalReview> findByRentalListingIdOrderByCreatedAtDesc(UUID rentalListingId, Pageable pageable);
    @Query("select avg(r.rating), count(r) from RentalReview r where r.rentalListingId = :listingId")
    List<Object[]> aggregate(UUID listingId);
}
