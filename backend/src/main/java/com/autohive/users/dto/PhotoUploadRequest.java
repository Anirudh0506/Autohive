package com.autohive.users.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PhotoUploadRequest(
        @NotBlank @Pattern(regexp = "image/(jpeg|png|webp)", message = "Only JPEG, PNG or WebP images are allowed")
                String contentType,
        @Min(1) @Max(5 * 1024 * 1024) long sizeBytes) {}
