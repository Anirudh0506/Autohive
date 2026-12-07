package com.autohive.users.dto;

import com.autohive.common.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank @Size(max = 128) String currentPassword, @NotBlank @StrongPassword String newPassword) {}
