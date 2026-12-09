package com.autohive.rentals.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.listings.dto.SellDtos.RejectRequest;
import com.autohive.rentals.domain.RentalStatus;
import com.autohive.rentals.dto.RentalDtos.PartnerRentalDto;
import com.autohive.rentals.dto.RentalDtos.RentalSummary;
import com.autohive.rentals.service.PartnerRentalService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin: Rental verification")
@RestController
@RequestMapping("/api/v1/admin/rentals")
@PreAuthorize("hasRole('ADMIN')")
public class AdminRentalController {

    private final PartnerRentalService service;

    public AdminRentalController(PartnerRentalService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<RentalSummary>> queue(@RequestParam(required = false) RentalStatus status, @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.page(service.verificationQueue(status, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<PartnerRentalDto> detail(@PathVariable UUID id) {
        return ApiResponse.ok(service.adminView(id));
    }

    @GetMapping("/{id}/documents/{documentId}/url")
    public ApiResponse<Map<String, String>> documentUrl(@PathVariable UUID id, @PathVariable UUID documentId) {
        return ApiResponse.ok(Map.of("url", service.adminDocumentUrl(id, documentId)));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<RentalSummary> approve(@PathVariable UUID id) {
        return ApiResponse.ok(service.approve(id));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<RentalSummary> reject(@PathVariable UUID id, @Valid @RequestBody RejectRequest req) {
        return ApiResponse.ok(service.reject(id, req.reason()));
    }
}
