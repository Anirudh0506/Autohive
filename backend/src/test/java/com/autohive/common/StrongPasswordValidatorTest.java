package com.autohive.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.autohive.common.validation.StrongPasswordValidator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StrongPasswordValidatorTest {

    private final StrongPasswordValidator validator = new StrongPasswordValidator();

    @ParameterizedTest
    @ValueSource(strings = {"Abcdefg1", "Str0ngPassw0rd", "Zz9!zzzzzz"})
    void accepts(String pw) {
        assertThat(validator.isValid(pw, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"short1A", "alllowercase1", "ALLUPPERCASE1", "NoDigitsHere", ""})
    void rejects(String pw) {
        assertThat(validator.isValid(pw, null)).isFalse();
    }

    @org.junit.jupiter.api.Test
    void rejectsOver72Bytes() {
        assertThat(validator.isValid("Aa1" + "x".repeat(70), null)).isFalse();
        assertThat(validator.isValid(null, null)).isFalse();
    }
}
