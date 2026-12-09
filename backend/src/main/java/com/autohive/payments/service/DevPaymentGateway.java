package com.autohive.payments.service;

import com.autohive.config.AppProperties;
import com.autohive.payments.domain.Payment;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * DEVELOPMENT ADAPTER. No money moves and no external service is called. It signs and verifies "payments" with an
 * HMAC just like a real gateway would, so the booking flow exercises the same verification path. Everything it produces
 * is labelled DEV_SIMULATED in the database, API and UI. It is disabled when {@code autohive.payments.gateway} is not "dev".
 */
@Component
@ConditionalOnProperty(name = "autohive.payments.gateway", havingValue = "dev", matchIfMissing = true)
public class DevPaymentGateway implements PaymentGateway {

    private final byte[] secret;

    public DevPaymentGateway(AppProperties props) {
        this.secret = ("dev-gateway|" + props.jwt().secret()).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Payment.Gateway kind() {
        return Payment.Gateway.DEV_SIMULATED;
    }

    @Override
    public boolean simulated() {
        return true;
    }

    @Override
    public Order createOrder(long amountPaise, String receipt) {
        return new Order("dev_order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
    }

    @Override
    public boolean verifySignature(String orderId, String paymentId, String signature) {
        if (orderId == null || paymentId == null || signature == null) {
            return false;
        }
        return MessageDigest.isEqual(sign(orderId, paymentId).getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String refund(String gatewayPaymentId, long amountPaise) {
        return "dev_refund_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    /** Only the dev adapter can do this: produce the payment id and signature a customer's checkout would have returned. */
    public String[] simulateCheckout(String orderId) {
        String paymentId = "dev_pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        return new String[] {paymentId, sign(orderId, paymentId)};
    }

    private String sign(String orderId, String paymentId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
