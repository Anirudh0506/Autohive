package com.autohive.auth.dto;

import com.autohive.common.validation.IndianMobile;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpVerifyRequest(
        @NotBlank @IndianMobile String phone, @NotBlank @Pattern(regexp = "\\d{4,8}", message = "OTP must be numeric") String otp) {}
