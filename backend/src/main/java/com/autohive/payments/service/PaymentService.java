package com.autohive.payments.service;

import com.autohive.bookings.domain.BookingStatus;
import com.autohive.bookings.domain.RentalBooking;
import com.autohive.bookings.repo.RentalBookingRepository;
import com.autohive.bookings.service.BookingLifecycle;
import com.autohive.bookings.service.BookingLifecycle.PaidOutcome;
import com.autohive.common.audit.AuditService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.payments.domain.Payment;
import com.autohive.payments.domain.Refund;
import com.autohive.payments.repo.PaymentRepository;
import com.autohive.payments.repo.RefundRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Payment orchestration. A payment is only trusted after {@link PaymentGateway#verifySignature} succeeds on the backend, and the booking is
 * confirmed in the same transaction. The amount always comes from the booking, never from the client.
 */
@Service
public class PaymentService {

    public record PaymentView(UUID id, UUID bookingId, String gateway, boolean simulated, String orderId, BigDecimal amount, String currency, String status,
                              String receiptNo) {}

    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final RentalBookingRepository bookings;
    private final BookingLifecycle lifecycle;
    private final PaymentGateway gateway;
    private final AuditService audit;
    private final Clock clock;

    public PaymentService(PaymentRepository payments, RefundRepository refunds, RentalBookingRepository bookings, BookingLifecycle lifecycle,
                          PaymentGateway gateway, AuditService audit, Clock clock) {
        this.payments = payments;
        this.refunds = refunds;
        this.bookings = bookings;
        this.lifecycle = lifecycle;
        this.gateway = gateway;
        this.audit = audit;
        this.clock = clock;
    }

    public boolean simulated() {
        return gateway.simulated();
    }

    public String mode() {
        return gateway.kind().name();
    }

    @Transactional
    public PaymentView initiate(UUID renterId, UUID bookingId) {
        RentalBooking b = ownedBooking(renterId, bookingId);
        if (b.getStatus() != BookingStatus.PAYMENT_PENDING) {
            throw new AppException(ErrorCode.INVALID_STATE, "This booking is not waiting for payment");
        }
        Instant now = clock.instant();
        if (b.getHoldExpiresAt() == null || !b.getHoldExpiresAt().isAfter(now)) {
            throw new AppException(ErrorCode.HOLD_EXPIRED, "Your hold on this car has expired. Please start again.");
        }
        List<String> missing = new ArrayList<>();
        if (b.getDriverName() == null || b.getLicenceNumberEnc() == null) {
            missing.add("driver details");
        }
        if (b.getLicenceDocKey() == null) {
            missing.add("driving licence photo");
        }
        if (b.getTermsAcceptedAt() == null) {
            missing.add("acceptance of the rental terms");
        }
        if (!missing.isEmpty()) {
            throw new AppException(ErrorCode.INVALID_STATE, "Before paying, complete: " + String.join(", ", missing));
        }
        Payment existing = payments.findByBookingIdOrderByCreatedAtDesc(bookingId).stream().filter(p -> p.getStatus() == Payment.Status.CREATED).findFirst().orElse(null);
        if (existing != null) {
            return view(existing);
        }
        Payment p = new Payment();
        p.setBookingId(bookingId);
        p.setGateway(gateway.kind());
        p.setAmount(b.getTotalAmount());
        p.setReceiptNo("RC-" + b.getBookingRef());
        p.setGatewayOrderId(gateway.createOrder(b.getTotalAmount().movePointRight(2).longValueExact(), b.getBookingRef()).orderId());
        payments.save(p);
        audit.recordAs(renterId, "PAYMENT_INITIATED", "Payment", p.getId(), Map.of("gateway", p.getGateway().name(), "amount", p.getAmount().toPlainString()));
        return view(p);
    }

    /** noRollbackFor: when the car was taken meanwhile we still need the automatic refund record to be saved. */
    @Transactional(noRollbackFor = AppException.class)
    public PaymentView verify(UUID renterId, UUID paymentId, String orderId, String gatewayPaymentId, String signature) {
        Payment p = payments.lockById(paymentId).orElseThrow(() -> AppException.notFound("Payment"));
        RentalBooking b = ownedBooking(renterId, p.getBookingId());
        if (p.getStatus() == Payment.Status.SUCCEEDED) {
            return view(p); // idempotent: a repeated callback changes nothing
        }
        if (p.getStatus() != Payment.Status.CREATED) {
            throw new AppException(ErrorCode.INVALID_STATE, "This payment can no longer be completed");
        }
        if (!p.getGatewayOrderId().equals(orderId) || !gateway.verifySignature(orderId, gatewayPaymentId, signature)) {
            throw new AppException(ErrorCode.PAYMENT_VERIFICATION_FAILED, "We could not verify this payment. No booking was confirmed.");
        }
        p.setGatewayPaymentId(gatewayPaymentId);
        p.setStatus(Payment.Status.SUCCEEDED);
        p.setVerifiedAt(clock.instant());
        PaidOutcome outcome = lifecycle.confirmPaid(b.getId());
        audit.recordAs(renterId, "PAYMENT_VERIFIED", "Payment", p.getId(), Map.of("outcome", outcome.name()));
        if (outcome == PaidOutcome.UNAVAILABLE) {
            refund(p, p.getAmount(), Refund.Reason.EXPIRED_PAID);
            throw new AppException(ErrorCode.VEHICLE_UNAVAILABLE, "Your payment arrived after the hold expired and the car is no longer available. It has been refunded in full.");
        }
        return view(p);
    }

    /**
     * Called by the provider webhook after its signature was verified. Covers the case where the customer paid but never returned to our site.
     * The amount in the event must match the amount we stored. Idempotent: an already-succeeded payment is left alone.
     */
    @Transactional(noRollbackFor = AppException.class)
    public boolean confirmFromWebhook(String orderId, String gatewayPaymentId, long amountPaise) {
        Payment p = payments.lockByGatewayOrderId(orderId).orElse(null);
        if (p == null || p.getStatus() != Payment.Status.CREATED) {
            return false;
        }
        if (p.getAmount().movePointRight(2).longValueExact() != amountPaise) {
            audit.recordAs(null, "PAYMENT_WEBHOOK_AMOUNT_MISMATCH", "Payment", p.getId(), Map.of("expected", p.getAmount().toPlainString(), "paise", amountPaise));
            return false;
        }
        p.setGatewayPaymentId(gatewayPaymentId);
        p.setStatus(Payment.Status.SUCCEEDED);
        p.setVerifiedAt(clock.instant());
        PaidOutcome outcome = lifecycle.confirmPaid(p.getBookingId());
        audit.recordAs(null, "PAYMENT_CONFIRMED_BY_WEBHOOK", "Payment", p.getId(), Map.of("outcome", outcome.name()));
        if (outcome == PaidOutcome.UNAVAILABLE) {
            refund(p, p.getAmount(), Refund.Reason.EXPIRED_PAID);
        }
        return true;
    }
    /** Development only: produces the checkout result a real gateway would have sent, then runs the normal verification. */
    @Transactional(noRollbackFor = AppException.class)
    public PaymentView simulate(UUID renterId, UUID paymentId) {
        if (!(gateway instanceof DevPaymentGateway dev)) {
            throw AppException.forbidden("Simulated payments are not available");
        }
        Payment p = payments.findById(paymentId).orElseThrow(() -> AppException.notFound("Payment"));
        ownedBooking(renterId, p.getBookingId());
        String[] result = dev.simulateCheckout(p.getGatewayOrderId());
        return verify(renterId, paymentId, p.getGatewayOrderId(), result[0], result[1]);
    }

    /** Refunds part or all of a payment through the gateway and records it. */
    @Transactional
    public Refund refund(Payment p, BigDecimal amount, Refund.Reason reason) {
        Refund r = new Refund();
        r.setPaymentId(p.getId());
        r.setBookingId(p.getBookingId());
        r.setAmount(amount);
        r.setReason(reason);
        if (amount.signum() > 0) {
            r.setGatewayRefundId(gateway.refund(p.getGatewayPaymentId(), amount.movePointRight(2).longValueExact()));
        }
        r.setStatus(Refund.Status.SUCCEEDED);
        refunds.save(r);
        BigDecimal refunded = refunds.findByBookingId(p.getBookingId()).stream().map(Refund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        p.setStatus(refunded.compareTo(p.getAmount()) >= 0 ? Payment.Status.REFUNDED : Payment.Status.PARTIALLY_REFUNDED);
        audit.recordAs(null, "REFUND_RECORDED", "Refund", r.getId(), Map.of("amount", amount.toPlainString(), "reason", reason.name()));
        return r;
    }

    @Transactional(readOnly = true)
    public Payment latestSucceeded(UUID bookingId) {
        return payments.findByBookingIdOrderByCreatedAtDesc(bookingId).stream()
                .filter(p -> p.getStatus() == Payment.Status.SUCCEEDED || p.getStatus() == Payment.Status.REFUNDED || p.getStatus() == Payment.Status.PARTIALLY_REFUNDED)
                .findFirst().orElse(null);
    }

    @Transactional(readOnly = true)
    public PaymentView get(UUID renterId, UUID paymentId) {
        Payment p = payments.findById(paymentId).orElseThrow(() -> AppException.notFound("Payment"));
        ownedBooking(renterId, p.getBookingId());
        return view(p);
    }

    private RentalBooking ownedBooking(UUID renterId, UUID bookingId) {
        return bookings.findById(bookingId).filter(b -> b.getRenterId().equals(renterId)).orElseThrow(() -> AppException.notFound("Booking"));
    }

    private PaymentView view(Payment p) {
        return new PaymentView(p.getId(), p.getBookingId(), p.getGateway().name(), p.getGateway() == Payment.Gateway.DEV_SIMULATED, p.getGatewayOrderId(), p.getAmount(),
                p.getCurrency(), p.getStatus().name(), p.getReceiptNo());
    }
}
