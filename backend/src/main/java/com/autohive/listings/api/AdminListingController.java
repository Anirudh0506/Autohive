package com.autohive.listings.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.dto.ListingDtos.ListingDetail;
import com.autohive.listings.dto.ListingDtos.ListingSummary;
import com.autohive.listings.dto.SellDtos.RejectRequest;
import com.autohive.listings.service.ListingModerationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin: Listing moderation")
@RestController
@RequestMapping("/api/v1/admin/listings")
@PreAuthorize("hasRole('ADMIN')")
public class AdminListingController {

    private final ListingModerationService moderation;

    public AdminListingController(ListingModerationService moderation) {
        this.moderation = moderation;
    }

    @GetMapping
    public ApiResponse<List<ListingSummary>> queue(@RequestParam(required = false) ListingStatus status, @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.page(moderation.queue(status, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<ListingDetail> detail(@PathVariable UUID id) {
        return ApiResponse.ok(moderation.detail(id));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<ListingSummary> approve(@PathVariable UUID id) {
        return ApiResponse.ok(moderation.approve(id));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<ListingSummary> reject(@PathVariable UUID id, @Valid @RequestBody RejectRequest req) {
        return ApiResponse.ok(moderation.reject(id, req.reason()));
    }
}
