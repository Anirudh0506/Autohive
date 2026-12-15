package com.autohive.payments.service;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.payments.domain.Payment;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
/**
 * Razorpay adapter (Orders and Refunds REST API, checkout signature check). Active only when {@code autohive.payments.gateway=razorpay}
 * and the key id and secret are set, otherwise the application refuses to start. It has unit tests for the signature logic but has NOT
 * been exercised against Razorpay's live or test servers in this build, so verify it with test-mode keys before relying on it.
 */
@Component
@ConditionalOnProperty(name = "autohive.payments.gateway", havingValue = "razorpay")
public class RazorpayGateway implements PaymentGateway {
    private static final String API = "https://api.razorpay.com/v1";
    private final String keyId;
    private final String keySecret;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    public RazorpayGateway(@Value("${autohive.payments.razorpay.key-id:}") String keyId, @Value("${autohive.payments.razorpay.key-secret:}") String keySecret,
                           ObjectMapper json) {
        if (keyId.isBlank() || keySecret.isBlank()) {
            throw new IllegalStateException("autohive.payments.gateway=razorpay needs RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET");
        }
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.json = json;
    }
    @Override
    public Payment.Gateway kind() {
        return Payment.Gateway.RAZORPAY;
    }
    @Override
    public boolean simulated() {
        return false;
    }
    @Override
    public Order createOrder(long amountPaise, String receipt) {
        JsonNode res = post("/orders", Map.of("amount", amountPaise, "currency", "INR", "receipt", receipt));
        return new Order(res.path("id").asText());
    }
    /** Razorpay checkout signature: HMAC-SHA256 of "order_id|payment_id" keyed with the key secret. */
    @Override
    public boolean verifySignature(String orderId, String paymentId, String signature) {
        return orderId != null && paymentId != null && Hmac.matches(keySecret, orderId + "|" + paymentId, signature);
    }
    @Override
    public String refund(String gatewayPaymentId, long amountPaise) {
        return post("/payments/" + gatewayPaymentId + "/refund", Map.of("amount", amountPaise)).path("id").asText();
    }
    private JsonNode post(String path, Object body) {
        try {
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder(URI.create(API + path)).timeout(Duration.ofSeconds(15)).header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                throw new AppException(ErrorCode.PAYMENT_VERIFICATION_FAILED, "The payment provider rejected the request");
            }
            return json.readTree(res.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AppException(ErrorCode.PAYMENT_VERIFICATION_FAILED, "The payment provider could not be reached");
        } catch (java.io.IOException e) {
            throw new AppException(ErrorCode.PAYMENT_VERIFICATION_FAILED, "The payment provider could not be reached");
        }
    }
}
