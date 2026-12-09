package com.autohive.bookings.dto;

import com.autohive.bookings.domain.BookingStatus;
import com.autohive.listings.dto.ListingDtos.ImageDto;
import com.autohive.rentals.dto.RentalDtos.LocationDto;
import com.autohive.rentals.dto.RentalDtos.QuoteDto;
import com.autohive.rentals.domain.BookingMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class BookingDtos {
    private BookingDtos() {}

    public record CreateBookingRequest(@NotNull UUID rentalId, @NotNull Instant startAt, @NotNull Instant endAt, @NotNull UUID pickupLocationId,
                                       @NotNull UUID dropLocationId) {}

    public record DriverRequest(
            @NotBlank @Size(min = 2, max = 100) String driverName,
            @NotBlank @com.autohive.common.validation.IndianMobile String driverPhone,
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9 /-]{8,20}$", message = "Enter your driving licence number") String licenceNumber) {}

    public record LicenceUploadRequest(@NotBlank @Pattern(regexp = "image/(jpeg|png|webp)|application/pdf") String contentType, @Min(1) @Max(10 * 1024 * 1024) long sizeBytes) {}

    public record LicenceConfirmRequest(@NotBlank @Size(max = 255) String key) {}

    public record CancelRequest(@Size(max = 300) String reason) {}

    public record OdometerRequest(@NotNull @Min(0) @Max(2_000_000) Integer odometer) {}

    public record RentalRef(UUID id, String title, String city, ImageDto cover, String partnerName, BookingMode bookingMode) {}

    public record RenterInfo(String name, String phone) {}

    public record BookingDto(
            UUID id, String ref, BookingStatus status, RentalRef rental, LocationDto pickup, LocationDto dropoff, Instant startAt, Instant endAt,
            Instant holdExpiresAt, QuoteDto quote, String driverName, String driverPhone, boolean licenceProvided, boolean termsAccepted,
            String cancelReason, BigDecimal refundAmount, Instant createdAt, String paymentMode, boolean paid, String receiptNo, Integer odometerStart,
            Integer odometerEnd, RenterInfo renter) {}

    public record CancellationPreview(boolean eligible, long hoursBeforePickup, BigDecimal refundPercent, BigDecimal refundAmount, BigDecimal depositRefund, String note) {}

    public record LicenceView(String licenceNumber, String documentUrl, String driverName) {}

    public record Receipt(String receiptNo, String bookingRef, Instant paidAt, String rentalTitle, String partnerName, String renterName, Instant startAt,
                          Instant endAt, QuoteDto quote, BigDecimal amountPaid, BigDecimal refundAmount, String paymentMode, String notice) {}
}
