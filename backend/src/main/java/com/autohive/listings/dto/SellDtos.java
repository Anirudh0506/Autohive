package com.autohive.listings.dto;

import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.domain.SellerEnquiry;
import com.autohive.listings.domain.TestDriveRequest;
import com.autohive.listings.dto.ListingDtos.ImageDto;
import com.autohive.listings.dto.ListingDtos.ListingSummary;
import com.autohive.listings.dto.ListingDtos.TrustFactDto;
import com.autohive.vehicles.domain.ImageKind;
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
import java.util.Map;
import java.util.UUID;

/** Request and response shapes for selling, moderation, favourites, enquiries and test drives. */
public final class SellDtos {
    private SellDtos() {}

    public static final String REGISTRATION_PATTERN = "^[A-Za-z]{2}[ -]?[0-9]{1,2}[ -]?[A-Za-z]{0,3}[ -]?[0-9]{4}$";

    public record ListingRequest(
            @NotNull UUID variantId,
            @NotBlank @Pattern(regexp = REGISTRATION_PATTERN, message = "Enter a valid registration number, e.g. TS09AB1234") String registrationNumber,
            @Min(1990) @Max(2100) int manufactureYear,
            @Min(1990) @Max(2100) int registrationYear,
            @Min(0) @Max(1_000_000) int kmDriven,
            @Min(1) @Max(9) int ownersCount,
            @Size(max = 40) String colour,
            @NotBlank @Size(max = 60) String city,
            @Size(max = 80) String locality,
            @NotNull @DecimalMin(value = "10000", message = "Price must be at least ₹10,000") @DecimalMax(value = "500000000") BigDecimal askingPrice,
            @Size(max = 4000) String description,
            @Size(max = 1000) String conditionNotes,
            /** Optional seller statements keyed by ACCIDENT_DISCLOSURE, INSURANCE, PUC, SERVICE_HISTORY. Stored as seller-provided. */
            Map<@NotBlank String, @Size(max = 300) String> facts) {}

    public record ListingStats(int views, long favourites, long enquiries, long testDrives) {}

    public record SellerListingDto(
            ListingSummary summary, ListingStatus status, String rejectReason, String registrationNumber, UUID variantId, String modelSlug,
            int registrationYear, String colour, String description, String conditionNotes, List<ImageDto> images, List<TrustFactDto> trust,
            ListingStats stats, Instant createdAt, boolean demo) {}

    public record UploadFile(
            @NotBlank @Pattern(regexp = "image/(jpeg|png|webp)", message = "Only JPEG, PNG or WebP images are allowed") String contentType,
            @Min(1) @Max(8 * 1024 * 1024) long sizeBytes) {}

    public record UploadUrlsRequest(@NotEmpty @Size(max = 12) List<@Valid UploadFile> files) {}

    public record UploadSlot(String url, String key, String contentType, long contentLength, long expiresInSeconds) {}

    public record ConfirmImage(@NotBlank @Size(max = 255) String key, ImageKind kind) {}

    public record ConfirmImagesRequest(@NotEmpty @Size(max = 12) List<@Valid ConfirmImage> images) {}

    public record ImageOrderRequest(@NotEmpty List<UUID> imageIds) {}

    public record RejectRequest(@NotBlank @Size(min = 5, max = 500) String reason) {}

    public record SellerDashboard(long active, long pendingReview, long drafts, long paused, long rejected, long sold, long totalViews,
                                  long favouritesReceived, long newEnquiries, long pendingTestDrives) {}

    // ---- buyer engagement ----

    public record EnquiryRequest(@Size(max = 1000) String message, SellerEnquiry.Kind kind) {}

    public record TestDriveBody(@NotNull Instant preferredAt, @Size(max = 500) String note) {}

    public record ReplyRequest(@NotBlank @Size(max = 1000) String reply) {}

    public record TestDriveDecision(@NotNull TestDriveRequest.Status status, @Size(max = 500) String note) {}

    public record ListingRef(UUID id, String title, ImageDto cover) {}

    /** What a seller sees: the buyer's name and the phone number the buyer chose to share by contacting them. */
    public record SellerEnquiryDto(UUID id, ListingRef listing, String buyerName, String contactPhone, SellerEnquiry.Kind kind, String message,
                                   SellerEnquiry.Status status, String reply, Instant createdAt, Instant repliedAt) {}

    public record SellerTestDriveDto(UUID id, ListingRef listing, String buyerName, String contactPhone, Instant preferredAt, String note,
                                     TestDriveRequest.Status status, String sellerNote, Instant createdAt) {}

    /** What a buyer sees. The seller's phone number is never included. */
    public record MyEnquiryDto(UUID id, ListingRef listing, SellerEnquiry.Kind kind, String message, SellerEnquiry.Status status, String reply,
                               Instant createdAt, Instant repliedAt) {}

    public record MyTestDriveDto(UUID id, ListingRef listing, Instant preferredAt, String note, TestDriveRequest.Status status, String sellerNote,
                                 Instant createdAt) {}

    public record FavouriteDto(ListingSummary listing, java.math.BigDecimal priceAtSave, Instant savedAt, boolean priceDropped) {}
}
