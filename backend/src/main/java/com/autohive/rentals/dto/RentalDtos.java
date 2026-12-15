package com.autohive.rentals.dto;

import com.autohive.listings.dto.ListingDtos.ImageDto;
import com.autohive.listings.dto.ListingDtos.Specs;
import com.autohive.rentals.domain.BookingMode;
import com.autohive.rentals.domain.RentalStatus;
import com.autohive.vehicles.domain.BodyType;
import com.autohive.vehicles.domain.FuelType;
import com.autohive.vehicles.domain.Transmission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class RentalDtos {
    private RentalDtos() {}

    public record LocationDto(UUID id, String name, String address, String city, boolean pickup, boolean dropoff) {}

    public record PartnerCard(UUID id, String name, String type, boolean demo) {}

    public record RentalSummary(
            UUID id, String title, String brand, String model, BodyType bodyType, FuelType fuel, Transmission transmission, int seats, int year,
            String city, BigDecimal dailyPrice, BigDecimal hourlyPrice, BigDecimal securityDeposit, int kmAllowancePerDay, BookingMode bookingMode,
            boolean featured, boolean demo, ImageDto cover, PartnerCard partner, BigDecimal ratingAvg, int reviewCount) {}

    public record CancellationTierDto(int minHoursBeforePickup, BigDecimal refundPercent) {}

    public record RentalDetail(
            RentalSummary summary, String description, BigDecimal excessKmRate, String fuelPolicy, String insuranceInfo, String pickupInstructions,
            int minDurationHours, int maxDurationDays, int minNoticeHours, BigDecimal weeklyDiscountPct, List<CancellationTierDto> cancellationTiers,
            List<LocationDto> locations, List<ImageDto> images, Specs specs, String colour) {}

    public record QuoteDto(
            Instant startAt, Instant endAt, long hours, long days, String pricingBasis, BigDecimal baseAmount, BigDecimal discountAmount,
            BigDecimal rentalCharge, BigDecimal platformFee, BigDecimal gstAmount, BigDecimal depositAmount, BigDecimal totalAmount, int kmAllowance,
            BigDecimal excessKmRate, BigDecimal gstRatePercent, BigDecimal platformFeePercent) {}

    public record QuoteRequest(@NotNull Instant startAt, @NotNull Instant endAt) {}

    public record UnavailableRange(Instant from, Instant to, String reason) {}

    public record RentalFilter(String city, Instant from, Instant to, List<BodyType> categories, List<FuelType> fuels, List<Transmission> transmissions,
                               Integer minSeats, BigDecimal minPrice, BigDecimal maxPrice, String sort) {}

    // ---------------------------------------------------------------- partner

    public record LocationRequest(@NotBlank @Size(max = 120) String name, @NotBlank @Size(max = 250) String address, boolean pickup, boolean dropoff) {}

    public record RentalRequest(
            @NotNull UUID variantId,
            @NotBlank @Pattern(regexp = com.autohive.listings.dto.SellDtos.REGISTRATION_PATTERN, message = "Enter a valid registration number, e.g. TS09AB1234") String registrationNumber,
            @Min(1990) @Max(2100) int manufactureYear,
            @Min(0) @Max(1_000_000) int kmDriven,
            @Size(max = 40) String colour,
            @NotBlank @Size(max = 60) String city,
            @NotNull @DecimalMin("100") @DecimalMax("100000") BigDecimal dailyPrice,
            @DecimalMin("20") @DecimalMax("20000") BigDecimal hourlyPrice,
            @DecimalMin("0") @DecimalMax("60") BigDecimal weeklyDiscountPct,
            @NotNull @DecimalMin("0") @DecimalMax("500000") BigDecimal securityDeposit,
            @Min(20) @Max(2000) int kmAllowancePerDay,
            @NotNull @DecimalMin("1") @DecimalMax("500") BigDecimal excessKmRate,
            @Size(max = 200) String fuelPolicy,
            @Min(1) @Max(72) int minDurationHours,
            @Min(1) @Max(90) int maxDurationDays,
            @Min(0) @Max(72) int minNoticeHours,
            @NotNull BookingMode bookingMode,
            @Size(max = 300) String insuranceInfo,
            @Size(max = 1000) String pickupInstructions,
            @Size(max = 2000) String description,
            @NotEmpty @Size(max = 8) List<@Valid LocationRequest> locations) {}

    public record PartnerRentalDto(
            RentalSummary summary, RentalStatus status, String rejectReason, String registrationNumber, UUID variantId, String modelSlug, int manufactureYear,
            int kmDriven, String colour, BigDecimal weeklyDiscountPct, String fuelPolicy, int minDurationHours, int maxDurationDays, int minNoticeHours,
            BigDecimal excessKmRate, String insuranceInfo, String pickupInstructions, String description, List<LocationDto> locations, List<ImageDto> images,
            List<DocumentDto> documents, List<BlackoutDto> blackouts, boolean demo) {}

    public record DocumentDto(UUID id, String type, String status, String rejectReason) {}

    public record BlackoutDto(UUID id, Instant from, Instant to, String reason, String note) {}

    public record BlackoutRequest(@NotNull Instant from, @NotNull Instant to, @Pattern(regexp = "BLACKOUT|MAINTENANCE|OWNER_USE") String reason, @Size(max = 200) String note) {}

    public record DocUploadRequest(@NotBlank @Pattern(regexp = "RC|INSURANCE|OWNERSHIP_AUTH|PUC|OTHER") String type,
                                   @NotBlank @Pattern(regexp = "image/(jpeg|png|webp)|application/pdf") String contentType,
                                   @Min(1) @Max(10 * 1024 * 1024) long sizeBytes) {}

    public record DocConfirmRequest(@NotBlank @Size(max = 255) String key, @NotBlank @Pattern(regexp = "RC|INSURANCE|OWNERSHIP_AUTH|PUC|OTHER") String type) {}

    public record DocSlot(String url, String key, String contentType, long contentLength, long expiresInSeconds) {}

    public record PartnerDashboard(long active, long pendingVerification, long drafts, long pendingRequests, long upcoming, long ongoing, long completed,
                                   BigDecimal earningsCompleted, BigDecimal earningsUpcoming) {}
}
