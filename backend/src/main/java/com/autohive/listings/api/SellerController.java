package com.autohive.listings.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.dto.SellDtos.ConfirmImagesRequest;
import com.autohive.listings.dto.SellDtos.ImageOrderRequest;
import com.autohive.listings.dto.SellDtos.ListingRequest;
import com.autohive.listings.dto.SellDtos.ReplyRequest;
import com.autohive.listings.dto.SellDtos.SellerDashboard;
import com.autohive.listings.dto.SellDtos.SellerEnquiryDto;
import com.autohive.listings.dto.SellDtos.SellerListingDto;
import com.autohive.listings.dto.SellDtos.SellerTestDriveDto;
import com.autohive.listings.dto.SellDtos.TestDriveDecision;
import com.autohive.listings.dto.SellDtos.UploadSlot;
import com.autohive.listings.dto.SellDtos.UploadUrlsRequest;
import com.autohive.listings.service.EngagementService;
import com.autohive.listings.service.SellerListingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Sell")
@RestController
@RequestMapping("/api/v1/seller")
@PreAuthorize("hasAnyRole('SELLER','DEALER')")
public class SellerController {

    private final SellerListingService sell;
    private final EngagementService engagement;

    public SellerController(SellerListingService sell, EngagementService engagement) {
        this.sell = sell;
        this.engagement = engagement;
    }

    @PostMapping("/listings")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SellerListingDto> create(@Valid @RequestBody ListingRequest req) {
        return ApiResponse.ok(sell.create(CurrentUser.id(), req));
    }

    @PutMapping("/listings/{id}")
    public ApiResponse<SellerListingDto> update(@PathVariable UUID id, @Valid @RequestBody ListingRequest req) {
        return ApiResponse.ok(sell.update(CurrentUser.id(), id, req));
    }

    @GetMapping("/listings")
    public ApiResponse<List<SellerListingDto>> list(@RequestParam(required = false) ListingStatus status, @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.page(sell.list(CurrentUser.id(), status, page, size));
    }

    @GetMapping("/listings/{id}")
    public ApiResponse<SellerListingDto> get(@PathVariable UUID id) {
        return ApiResponse.ok(sell.get(CurrentUser.id(), id));
    }

    @PostMapping("/listings/{id}/images/upload-urls")
    public ApiResponse<List<UploadSlot>> uploadUrls(@PathVariable UUID id, @Valid @RequestBody UploadUrlsRequest req) {
        return ApiResponse.ok(sell.presignUploads(CurrentUser.id(), id, req.files()));
    }

    @PostMapping("/listings/{id}/images/confirm")
    public ApiResponse<SellerListingDto> confirmImages(@PathVariable UUID id, @Valid @RequestBody ConfirmImagesRequest req) {
        return ApiResponse.ok(sell.confirmImages(CurrentUser.id(), id, req.images()));
    }

    @PutMapping("/listings/{id}/images/order")
    public ApiResponse<SellerListingDto> reorder(@PathVariable UUID id, @Valid @RequestBody ImageOrderRequest req) {
        return ApiResponse.ok(sell.reorderImages(CurrentUser.id(), id, req.imageIds()));
    }

    @DeleteMapping("/listings/{id}/images/{imageId}")
    public ApiResponse<SellerListingDto> deleteImage(@PathVariable UUID id, @PathVariable UUID imageId) {
        return ApiResponse.ok(sell.deleteImage(CurrentUser.id(), id, imageId));
    }

    @PostMapping("/listings/{id}/submit")
    public ApiResponse<SellerListingDto> submit(@PathVariable UUID id) {
        return ApiResponse.ok(sell.submit(CurrentUser.id(), id));
    }

    @PostMapping("/listings/{id}/pause")
    public ApiResponse<SellerListingDto> pause(@PathVariable UUID id) {
        return ApiResponse.ok(sell.pause(CurrentUser.id(), id));
    }

    @PostMapping("/listings/{id}/resume")
    public ApiResponse<SellerListingDto> resume(@PathVariable UUID id) {
        return ApiResponse.ok(sell.resume(CurrentUser.id(), id));
    }

    @PostMapping("/listings/{id}/mark-sold")
    public ApiResponse<SellerListingDto> markSold(@PathVariable UUID id) {
        return ApiResponse.ok(sell.markSold(CurrentUser.id(), id));
    }

    @PostMapping("/listings/{id}/deactivate")
    public ApiResponse<SellerListingDto> deactivate(@PathVariable UUID id) {
        return ApiResponse.ok(sell.deactivate(CurrentUser.id(), id));
    }

    @GetMapping("/dashboard")
    public ApiResponse<SellerDashboard> dashboard() {
        return ApiResponse.ok(sell.dashboard(CurrentUser.id()));
    }

    @GetMapping("/enquiries")
    public ApiResponse<List<SellerEnquiryDto>> enquiries() {
        return ApiResponse.ok(engagement.sellerEnquiries(CurrentUser.id()));
    }

    @PostMapping("/enquiries/{id}/reply")
    public ApiResponse<SellerEnquiryDto> reply(@PathVariable UUID id, @Valid @RequestBody ReplyRequest req) {
        return ApiResponse.ok(engagement.reply(CurrentUser.id(), id, req.reply()));
    }

    @GetMapping("/test-drives")
    public ApiResponse<List<SellerTestDriveDto>> testDrives() {
        return ApiResponse.ok(engagement.sellerTestDrives(CurrentUser.id()));
    }

    @PatchMapping("/test-drives/{id}")
    public ApiResponse<Void> decide(@PathVariable UUID id, @Valid @RequestBody TestDriveDecision req) {
        engagement.decideTestDrive(CurrentUser.id(), id, req.status(), req.note());
        return ApiResponse.ok();
    }
}
