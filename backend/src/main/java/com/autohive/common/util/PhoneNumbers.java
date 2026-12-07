package com.autohive.common.util;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Indian mobile number normalisation to E.164 ({@code +91XXXXXXXXXX}). */
public final class PhoneNumbers {

    private static final Pattern INDIAN_MOBILE = Pattern.compile("^(?:\\+91|91|0)?([6-9]\\d{9})$");

    private PhoneNumbers() {}

    public static Optional<String> normalize(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String cleaned = raw.replaceAll("[\\s\\-()]", "");
        Matcher m = INDIAN_MOBILE.matcher(cleaned);
        return m.matches() ? Optional.of("+91" + m.group(1)) : Optional.empty();
    }
}
