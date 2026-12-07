package com.autohive.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code identifier} is an email address or an Indian mobile number. */
public record LoginRequest(@NotBlank @Size(max = 254) String identifier, @NotBlank @Size(max = 128) String password) {}
