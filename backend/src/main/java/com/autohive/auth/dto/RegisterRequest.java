package com.autohive.auth.dto;

import com.autohive.common.validation.IndianMobile;
import com.autohive.common.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @IndianMobile String phone,
        @NotBlank @StrongPassword String password,
        @NotBlank @Size(min = 2, max = 100) String fullName) {}
