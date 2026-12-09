package com.autohive.payments.domain;

import com.autohive.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
public class Payment extends BaseEntity {
    public enum Status { CREATED, SUCCEEDED, FAILED, REFUNDED, PARTIALLY_REFUNDED }

    public enum Gateway { RAZORPAY, DEV_SIMULATED }

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;

    @Enumerated(EnumType.STRING)
    private Gateway gateway;

    @Column(name = "gateway_order_id")
    private String gatewayOrderId;

    @Column(name = "gateway_payment_id")
    private String gatewayPaymentId;

    private BigDecimal amount;
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    private Status status = Status.CREATED;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "receipt_no")
    private String receiptNo;
}
