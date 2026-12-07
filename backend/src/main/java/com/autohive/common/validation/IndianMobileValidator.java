package com.autohive.common.validation;

import com.autohive.common.util.PhoneNumbers;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class IndianMobileValidator implements ConstraintValidator<IndianMobile, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value != null && PhoneNumbers.normalize(value).isPresent();
    }
}
