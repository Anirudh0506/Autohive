package com.autohive.bookings.domain;

import com.autohive.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** The generated {@code period} column is deliberately not mapped: the database derives it from start_at and end_at. */
@Entity
@Table(name = "rental_bookings")
@Getter
@Setter
@NoArgsConstructor
public class RentalBooking extends BaseEntity {

    @Column(name = "booking_ref", nullable = false)
    private String bookingRef;

    @Column(name = "rental_listing_id", nullable = false)
    private UUID rentalListingId;

    @Column(name = "renter_id", nullable = false)
    private UUID renterId;

    @Column(name = "pickup_location_id")
    private UUID pickupLocationId;

    @Column(name = "drop_location_id")
    private UUID dropLocationId;

    @Column(name = "start_at")
    private Instant startAt;

    @Column(name = "end_at")
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    private BookingStatus status;

    @Column(name = "hold_expires_at")
    private Instant holdExpiresAt;

    @Column(name = "base_amount")
    private BigDecimal baseAmount;

    @Column(name = "platform_fee")
    private BigDecimal platformFee;

    @Column(name = "gst_amount")
    private BigDecimal gstAmount;

    @Column(name = "deposit_amount")
    private BigDecimal depositAmount;

    @Column(name = "total_amount")
    private BigDecimal totalAmount;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "price_breakdown")
    private Map<String, Object> priceBreakdown;

    @Column(name = "driver_name")
    private String driverName;

    @Column(name = "driver_phone")
    private String driverPhone;

    @Column(name = "licence_number_enc")
    private String licenceNumberEnc;

    @Column(name = "licence_doc_key")
    private String licenceDocKey;

    @Column(name = "terms_accepted_at")
    private Instant termsAcceptedAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason")
    private String cancelReason;

    @Column(name = "refund_amount")
    private BigDecimal refundAmount;

    @Column(name = "odometer_start")
    private Integer odometerStart;

    @Column(name = "odometer_end")
    private Integer odometerEnd;

    @Column(name = "actual_return_at")
    private Instant actualReturnAt;

    @Version
    private long version;
}
