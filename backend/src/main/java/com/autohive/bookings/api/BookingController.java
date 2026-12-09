package com.autohive.bookings.api;

import com.autohive.bookings.dto.BookingDtos.BookingDto;
import com.autohive.bookings.dto.BookingDtos.CancelRequest;
import com.autohive.bookings.dto.BookingDtos.CancellationPreview;
import com.autohive.bookings.dto.BookingDtos.CreateBookingRequest;
import com.autohive.bookings.dto.BookingDtos.DriverRequest;
import com.autohive.bookings.dto.BookingDtos.LicenceConfirmRequest;
import com.autohive.bookings.dto.BookingDtos.LicenceUploadRequest;
import com.autohive.bookings.dto.BookingDtos.Receipt;
import com.autohive.bookings.service.BookingService;
import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.common.storage.StorageService.PresignedUpload;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Rent: bookings")
@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BookingDto> create(@Valid @RequestBody CreateBookingRequest req) {
        return ApiResponse.ok(service.create(CurrentUser.id(), req));
    }

    @GetMapping
    public ApiResponse<List<BookingDto>> list() {
        return ApiResponse.ok(service.list(CurrentUser.id()));
    }

    @GetMapping("/{id}")
    public ApiResponse<BookingDto> get(@PathVariable UUID id) {
        return ApiResponse.ok(service.get(CurrentUser.id(), id));
    }

    @PutMapping("/{id}/driver")
    public ApiResponse<BookingDto> driver(@PathVariable UUID id, @Valid @RequestBody DriverRequest req) {
        return ApiResponse.ok(service.setDriver(CurrentUser.id(), id, req));
    }

    @PostMapping("/{id}/licence/upload-url")
    public ApiResponse<PresignedUpload> licenceUrl(@PathVariable UUID id, @Valid @RequestBody LicenceUploadRequest req) {
        return ApiResponse.ok(service.licenceUploadUrl(CurrentUser.id(), id, req.contentType(), req.sizeBytes()));
    }

    @PostMapping("/{id}/licence/confirm")
    public ApiResponse<BookingDto> licenceConfirm(@PathVariable UUID id, @Valid @RequestBody LicenceConfirmRequest req) {
        return ApiResponse.ok(service.confirmLicenceUpload(CurrentUser.id(), id, req.key()));
    }

    @PostMapping("/{id}/accept-terms")
    public ApiResponse<BookingDto> terms(@PathVariable UUID id) {
        return ApiResponse.ok(service.acceptTerms(CurrentUser.id(), id));
    }

    @GetMapping("/{id}/cancellation-preview")
    public ApiResponse<CancellationPreview> preview(@PathVariable UUID id) {
        return ApiResponse.ok(service.preview(CurrentUser.id(), id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<BookingDto> cancel(@PathVariable UUID id, @Valid @RequestBody(required = false) CancelRequest req) {
        return ApiResponse.ok(service.cancel(CurrentUser.id(), id, req == null ? null : req.reason()));
    }

    @GetMapping("/{id}/receipt")
    public ApiResponse<Receipt> receipt(@PathVariable UUID id) {
        return ApiResponse.ok(service.receipt(CurrentUser.id(), id));
    }
}
