package com.autohive.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.autohive.common.util.PhoneNumbers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class PhoneNumbersTest {

    @ParameterizedTest
    @CsvSource({
        "9876543210,+919876543210",
        "+91 98765 43210,+919876543210",
        "91-9876543210,+919876543210",
        "09876543210,+919876543210",
        "(+91)6000000000,+916000000000"
    })
    void normalizesValidNumbers(String raw, String expected) {
        assertThat(PhoneNumbers.normalize(raw)).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"5876543210", "987654321", "98765432101", "abcdefghij", "+1 9876543210", ""})
    void rejectsInvalidNumbers(String raw) {
        assertThat(PhoneNumbers.normalize(raw)).isEmpty();
    }

    @Test
    void rejectsNull() {
        assertThat(PhoneNumbers.normalize(null)).isEmpty();
    }

    @Test
    void tenDigitNumberStartingWith91IsNotMistakenForCountryCode() {
        assertThat(PhoneNumbers.normalize("9123456789")).contains("+919123456789");
    }
}
