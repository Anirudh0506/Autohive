package com.autohive.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PhoneOtpVerifyRequest(@NotBlank @Pattern(regexp = "\\d{4,8}", message = "OTP must be numeric") String otp) {}
