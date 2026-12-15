package com.autohive.payments;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.autohive.payments.service.Hmac;
import com.autohive.support.RentalTestBase;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
@TestPropertySource(properties = "autohive.payments.razorpay.webhook-secret=whsec_test_value")
class PaymentWebhookIntegrationTest extends RentalTestBase {
    private static final String SECRET = "whsec_test_value";
    private String event(String eventId, String orderId, long paise) {
        return "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_" + eventId + "_" + UUID.randomUUID().toString().substring(0, 8) + "\",\"order_id\":\"" + orderId + "\",\"amount\":" + paise + "}}}}";
    }
    private org.springframework.test.web.servlet.ResultActions send(String body, String signature, String eventId) throws Exception {
        return mvc.perform(post("/api/v1/payments/webhook/razorpay").contentType(MediaType.APPLICATION_JSON).content(body)
                .header("X-Razorpay-Signature", signature).header("X-Razorpay-Event-Id", eventId));
    }
    private String orderOf(String paymentId) {
        return jdbc.queryForObject("select gateway_order_id from payments where id = ?::uuid", String.class, paymentId);
    }
    @Test
    void aSignedCaptureConfirmsTheBookingEvenIfTheCustomerNeverCameBack() throws Exception {
        TestUser u = register();
        String booking = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, booking);
        String order = orderOf(initiate(u, booking));
        String body = event("e1", order, 759600);
        send(body, Hmac.sha256Hex(SECRET, body), "evt_" + UUID.randomUUID()).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("applied"));
        assertThat(bookingStatus(booking)).isEqualTo("CONFIRMED");
    }
    @Test
    void aRepeatedDeliveryOfTheSameEventIsAcknowledgedButNotProcessedTwice() throws Exception {
        TestUser u = register();
        String booking = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, booking);
        String order = orderOf(initiate(u, booking));
        String body = event("e2", order, 759600);
        String sig = Hmac.sha256Hex(SECRET, body);
        String id = "evt_" + UUID.randomUUID();
        send(body, sig, id).andExpect(jsonPath("$.status").value("applied"));
        send(body, sig, id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("duplicate"));
    }
    @Test
    void aBadSignatureIsRejectedAndChangesNothing() throws Exception {
        TestUser u = register();
        String booking = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, booking);
        String order = orderOf(initiate(u, booking));
        String body = event("e3", order, 759600);
        send(body, Hmac.sha256Hex("wrong-secret", body), "evt_" + UUID.randomUUID()).andExpect(status().isUnprocessableEntity());
        send(body, "", "evt_" + UUID.randomUUID()).andExpect(status().isUnprocessableEntity());
        assertThat(bookingStatus(booking)).isEqualTo("PAYMENT_PENDING");
    }
    @Test
    void anAmountThatDoesNotMatchTheBookingIsIgnored() throws Exception {
        TestUser u = register();
        String booking = bookOk(u, rental, hoursFromNow(72), hoursFromNow(96));
        completeCheckout(u, booking);
        String order = orderOf(initiate(u, booking));
        String body = event("e4", order, 100);
        send(body, Hmac.sha256Hex(SECRET, body), "evt_" + UUID.randomUUID()).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ignored"));
        assertThat(bookingStatus(booking)).isEqualTo("PAYMENT_PENDING");
    }
}
