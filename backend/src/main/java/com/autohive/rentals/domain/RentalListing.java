package com.autohive.rentals.domain;

import com.autohive.common.BaseEntity;
import com.autohive.vehicles.domain.Vehicle;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "rental_listings")
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@NoArgsConstructor
public class RentalListing extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @Column(name = "partner_id", nullable = false)
    private UUID partnerId;

    private String title;
    private String description;
    private String city;

    @Column(name = "hourly_price")
    private BigDecimal hourlyPrice;

    @Column(name = "daily_price")
    private BigDecimal dailyPrice;

    @Column(name = "weekly_discount_pct")
    private BigDecimal weeklyDiscountPct = BigDecimal.ZERO;

    @Column(name = "security_deposit")
    private BigDecimal securityDeposit = BigDecimal.ZERO;

    @Column(name = "km_allowance_per_day")
    private int kmAllowancePerDay = 250;

    @Column(name = "excess_km_rate")
    private BigDecimal excessKmRate = BigDecimal.TEN;

    @Column(name = "fuel_policy")
    private String fuelPolicy = "Return with the same fuel level as at pickup";

    @Column(name = "min_duration_hours")
    private int minDurationHours = 4;

    @Column(name = "max_duration_days")
    private int maxDurationDays = 30;

    @Column(name = "min_notice_hours")
    private int minNoticeHours = 2;

    @Enumerated(EnumType.STRING)
    @Column(name = "booking_mode")
    private BookingMode bookingMode = BookingMode.INSTANT;

    @Column(name = "insurance_info")
    private String insuranceInfo;

    @Column(name = "pickup_instructions")
    private String pickupInstructions;

    @Enumerated(EnumType.STRING)
    private RentalStatus status = RentalStatus.DRAFT;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    private boolean featured;

    @Column(name = "is_demo")
    private boolean demo;

    @Column(name = "rating_avg")
    private java.math.BigDecimal ratingAvg;
    @Column(name = "review_count", nullable = false)
    private int reviewCount;
    @Column(name = "deleted_at")
    private Instant deletedAt;
}
