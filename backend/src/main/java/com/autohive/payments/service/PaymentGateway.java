package com.autohive.payments.service;

import com.autohive.payments.domain.Payment;

/**
 * Payment provider port. The booking logic only talks to this interface, so a Razorpay adapter can be added without
 * touching bookings. {@code verifySignature} must be checked on the backend before a payment is trusted.
 */
public interface PaymentGateway {

    record Order(String orderId) {}

    Payment.Gateway kind();

    /** True for adapters that do not move real money. The UI shows a visible banner in this case. */
    boolean simulated();

    Order createOrder(long amountPaise, String receipt);

    boolean verifySignature(String orderId, String paymentId, String signature);

    /** Returns the provider's refund id. */
    String refund(String gatewayPaymentId, long amountPaise);
}
