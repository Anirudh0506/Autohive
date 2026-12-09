package com.autohive.rentals.api;

import com.autohive.bookings.domain.BookingStatus;
import com.autohive.bookings.dto.BookingDtos.BookingDto;
import com.autohive.bookings.dto.BookingDtos.CancelRequest;
import com.autohive.bookings.dto.BookingDtos.LicenceView;
import com.autohive.bookings.dto.BookingDtos.OdometerRequest;
import com.autohive.bookings.service.BookingService;
import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.listings.dto.SellDtos.ConfirmImagesRequest;
import com.autohive.listings.dto.SellDtos.UploadSlot;
import com.autohive.listings.dto.SellDtos.UploadUrlsRequest;
import com.autohive.rentals.dto.RentalDtos.BlackoutRequest;
import com.autohive.rentals.dto.RentalDtos.DocConfirmRequest;
import com.autohive.rentals.dto.RentalDtos.DocSlot;
import com.autohive.rentals.dto.RentalDtos.DocUploadRequest;
import com.autohive.rentals.dto.RentalDtos.PartnerDashboard;
import com.autohive.rentals.dto.RentalDtos.PartnerRentalDto;
import com.autohive.rentals.dto.RentalDtos.RentalRequest;
import com.autohive.rentals.service.PartnerRentalService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Rent: partner")
@RestController
@RequestMapping("/api/v1/partner")
@PreAuthorize("hasRole('RENTAL_PARTNER')")
public class PartnerController {

    private final PartnerRentalService rentals;
    private final BookingService bookings;

    public PartnerController(PartnerRentalService rentals, BookingService bookings) {
        this.rentals = rentals;
        this.bookings = bookings;
    }

    @GetMapping("/dashboard")
    public ApiResponse<PartnerDashboard> dashboard() {
        return ApiResponse.ok(rentals.dashboard(CurrentUser.id()));
    }

    @PostMapping("/rentals")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PartnerRentalDto> create(@Valid @RequestBody RentalRequest req) {
        return ApiResponse.ok(rentals.create(CurrentUser.id(), req));
    }

    @GetMapping("/rentals")
    public ApiResponse<List<PartnerRentalDto>> list() {
        return ApiResponse.ok(rentals.list(CurrentUser.id()));
    }

    @GetMapping("/rentals/{id}")
    public ApiResponse<PartnerRentalDto> get(@PathVariable UUID id) {
        return ApiResponse.ok(rentals.get(CurrentUser.id(), id));
    }

    @PutMapping("/rentals/{id}")
    public ApiResponse<PartnerRentalDto> update(@PathVariable UUID id, @Valid @RequestBody RentalRequest req) {
        return ApiResponse.ok(rentals.update(CurrentUser.id(), id, req));
    }

    @PostMapping("/rentals/{id}/submit")
    public ApiResponse<PartnerRentalDto> submit(@PathVariable UUID id) {
        return ApiResponse.ok(rentals.submit(CurrentUser.id(), id));
    }

    @PostMapping("/rentals/{id}/pause")
    public ApiResponse<PartnerRentalDto> pause(@PathVariable UUID id) {
        return ApiResponse.ok(rentals.pause(CurrentUser.id(), id));
    }

    @PostMapping("/rentals/{id}/resume")
    public ApiResponse<PartnerRentalDto> resume(@PathVariable UUID id) {
        return ApiResponse.ok(rentals.resume(CurrentUser.id(), id));
    }

    @PostMapping("/rentals/{id}/images/upload-urls")
    public ApiResponse<List<UploadSlot>> imageUrls(@PathVariable UUID id, @Valid @RequestBody UploadUrlsRequest req) {
        return ApiResponse.ok(rentals.presignImages(CurrentUser.id(), id, req.files()));
    }

    @PostMapping("/rentals/{id}/images/confirm")
    public ApiResponse<PartnerRentalDto> imageConfirm(@PathVariable UUID id, @Valid @RequestBody ConfirmImagesRequest req) {
        return ApiResponse.ok(rentals.confirmImages(CurrentUser.id(), id, req.images()));
    }

    @DeleteMapping("/rentals/{id}/images/{imageId}")
    public ApiResponse<PartnerRentalDto> imageDelete(@PathVariable UUID id, @PathVariable UUID imageId) {
        return ApiResponse.ok(rentals.deleteImage(CurrentUser.id(), id, imageId));
    }

    @PostMapping("/rentals/{id}/documents/upload-url")
    public ApiResponse<DocSlot> docUrl(@PathVariable UUID id, @Valid @RequestBody DocUploadRequest req) {
        return ApiResponse.ok(rentals.presignDocument(CurrentUser.id(), id, req));
    }

    @PostMapping("/rentals/{id}/documents/confirm")
    public ApiResponse<PartnerRentalDto> docConfirm(@PathVariable UUID id, @Valid @RequestBody DocConfirmRequest req) {
        return ApiResponse.ok(rentals.confirmDocument(CurrentUser.id(), id, req));
    }

    @PostMapping("/rentals/{id}/blackouts")
    public ApiResponse<PartnerRentalDto> addBlackout(@PathVariable UUID id, @Valid @RequestBody BlackoutRequest req) {
        return ApiResponse.ok(rentals.addBlackout(CurrentUser.id(), id, req));
    }

    @DeleteMapping("/rentals/{id}/blackouts/{blackoutId}")
    public ApiResponse<PartnerRentalDto> removeBlackout(@PathVariable UUID id, @PathVariable UUID blackoutId) {
        return ApiResponse.ok(rentals.removeBlackout(CurrentUser.id(), id, blackoutId));
    }

    // ---- bookings on my cars

    @GetMapping("/bookings")
    public ApiResponse<List<BookingDto>> bookings(@RequestParam(required = false) BookingStatus status) {
        return ApiResponse.ok(bookings.forPartner(CurrentUser.id(), status));
    }

    @PostMapping("/bookings/{id}/approve")
    public ApiResponse<BookingDto> approve(@PathVariable UUID id) {
        return ApiResponse.ok(bookings.approve(CurrentUser.id(), id));
    }

    @PostMapping("/bookings/{id}/reject")
    public ApiResponse<BookingDto> reject(@PathVariable UUID id, @Valid @RequestBody(required = false) CancelRequest req) {
        return ApiResponse.ok(bookings.reject(CurrentUser.id(), id, req == null ? null : req.reason()));
    }

    @PostMapping("/bookings/{id}/cancel")
    public ApiResponse<BookingDto> cancel(@PathVariable UUID id, @Valid @RequestBody(required = false) CancelRequest req) {
        return ApiResponse.ok(bookings.cancelByPartner(CurrentUser.id(), id, req == null ? null : req.reason()));
    }

    @PostMapping("/bookings/{id}/handover")
    public ApiResponse<BookingDto> handover(@PathVariable UUID id, @Valid @RequestBody OdometerRequest req) {
        return ApiResponse.ok(bookings.handover(CurrentUser.id(), id, req.odometer()));
    }

    @PostMapping("/bookings/{id}/return")
    public ApiResponse<BookingDto> returned(@PathVariable UUID id, @Valid @RequestBody OdometerRequest req) {
        return ApiResponse.ok(bookings.returnVehicle(CurrentUser.id(), id, req.odometer()));
    }

    @GetMapping("/bookings/{id}/licence")
    public ApiResponse<LicenceView> licence(@PathVariable UUID id) {
        return ApiResponse.ok(bookings.licenceForPartner(CurrentUser.id(), id));
    }
}
