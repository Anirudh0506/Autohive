package com.autohive.reviews.domain;
import com.autohive.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
@Entity
@Table(name = "rental_reviews")
@Getter
@Setter
@NoArgsConstructor
public class RentalReview extends BaseEntity {
    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;
    @Column(name = "rental_listing_id", nullable = false)
    private UUID rentalListingId;
    @Column(name = "reviewer_id", nullable = false)
    private UUID reviewerId;
    private short rating;
    private String comment;
}
