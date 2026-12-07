package com.autohive.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {
    @Override
    public boolean isValid(String v, ConstraintValidatorContext ctx) {
        if (v == null || v.length() < 8 || v.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            return false;
        }
        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        for (char c : v.toCharArray()) {
            lower |= Character.isLowerCase(c);
            upper |= Character.isUpperCase(c);
            digit |= Character.isDigit(c);
        }
        return lower && upper && digit;
    }
}
