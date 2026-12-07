package com.autohive.auth.dto;

import com.autohive.common.validation.IndianMobile;
import jakarta.validation.constraints.NotBlank;

public record OtpRequest(@NotBlank @IndianMobile String phone) {}
