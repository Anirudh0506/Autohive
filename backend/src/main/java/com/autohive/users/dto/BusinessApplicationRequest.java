package com.autohive.users.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Application to become a dealer or rental partner. Reviewed by an administrator. */
public record BusinessApplicationRequest(
        @NotBlank @Size(min = 2, max = 150) String businessName,
        @Pattern(
                        regexp = "^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$",
                        message = "Enter a valid 15-character GSTIN")
                String gstin) {}
