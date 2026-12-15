package com.autohive.payments.api;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.payments.service.Hmac;
import com.autohive.payments.service.PaymentService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
/**
 * Razorpay webhook. The body is only trusted after its HMAC (keyed with the webhook secret) matches the signature header. Each event id is
 * processed once, because providers retry deliveries. Disabled (always rejects) until RAZORPAY_WEBHOOK_SECRET is set.
 */
@Tag(name = "Payments")
@RestController
@RequestMapping("/api/v1/payments/webhook")
public class PaymentWebhookController {
    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookController.class);
    private final PaymentService payments;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final String secret;
    public PaymentWebhookController(PaymentService payments, JdbcTemplate jdbc, ObjectMapper json, @Value("${autohive.payments.razorpay.webhook-secret:}") String secret) {
        this.payments = payments;
        this.jdbc = jdbc;
        this.json = json;
        this.secret = secret;
    }
    @PostMapping("/razorpay")
    public ResponseEntity<Map<String, Object>> razorpay(@RequestBody String body, @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
                                                       @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId) throws Exception {
        if (!Hmac.matches(secret, body, signature)) {
            throw new AppException(ErrorCode.PAYMENT_VERIFICATION_FAILED, "Invalid webhook signature");
        }
        JsonNode event = json.readTree(body);
        String type = event.path("event").asText("");
        String id = eventId != null && !eventId.isBlank() ? eventId : type + ":" + event.path("payload").path("payment").path("entity").path("id").asText("");
        int inserted = jdbc.update("insert into webhook_events (provider, event_id, event_type) values ('RAZORPAY', ?, ?) on conflict do nothing", id, type);
        if (inserted == 0) {
            return ResponseEntity.ok(Map.of("status", "duplicate"));
        }
        if ("payment.captured".equals(type)) {
            JsonNode pay = event.path("payload").path("payment").path("entity");
            boolean applied = payments.confirmFromWebhook(pay.path("order_id").asText(""), pay.path("id").asText(""), pay.path("amount").asLong(-1));
            log.info("Webhook {} order={} applied={}", type, pay.path("order_id").asText(), applied);
            return ResponseEntity.ok(Map.of("status", applied ? "applied" : "ignored"));
        }
        return ResponseEntity.ok(Map.of("status", "ignored"));
    }
}
