package com.autohive.users.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PhotoConfirmRequest(@NotBlank @Size(max = 255) String key) {}
