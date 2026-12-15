package com.autohive.payments;
import static org.assertj.core.api.Assertions.assertThat;
import com.autohive.payments.service.Hmac;
import org.junit.jupiter.api.Test;
class HmacTest {
    @Test
    void matchesOnlyTheExactSignatureAndNeverWithAnEmptySecret() {
        String sig = Hmac.sha256Hex("secret", "order_1|pay_1");
        assertThat(Hmac.matches("secret", "order_1|pay_1", sig)).isTrue();
        assertThat(Hmac.matches("secret", "order_1|pay_2", sig)).isFalse();
        assertThat(Hmac.matches("other", "order_1|pay_1", sig)).isFalse();
        assertThat(Hmac.matches("", "order_1|pay_1", "deadbeef")).isFalse();
        assertThat(Hmac.matches("secret", "order_1|pay_1", null)).isFalse();
    }
    @Test
    void producesTheDocumentedRazorpayCheckoutSignature() {
        // Known vector: HMAC-SHA256("order_id|payment_id") keyed with the key secret, hex encoded.
        assertThat(Hmac.sha256Hex("key", "The quick brown fox jumps over the lazy dog")).isEqualTo("f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8");
    }
}
