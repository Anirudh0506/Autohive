package com.autohive.listings.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.listings.dto.SellDtos.EnquiryRequest;
import com.autohive.listings.dto.SellDtos.FavouriteDto;
import com.autohive.listings.dto.SellDtos.MyEnquiryDto;
import com.autohive.listings.dto.SellDtos.MyTestDriveDto;
import com.autohive.listings.dto.SellDtos.TestDriveBody;
import com.autohive.listings.service.EngagementService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Buy: engagement")
@RestController
@RequestMapping("/api/v1")
public class EngagementController {

    private final EngagementService engagement;

    public EngagementController(EngagementService engagement) {
        this.engagement = engagement;
    }

    @GetMapping("/favourites")
    public ApiResponse<List<FavouriteDto>> favourites() {
        return ApiResponse.ok(engagement.favourites(CurrentUser.id()));
    }

    @GetMapping("/favourites/ids")
    public ApiResponse<List<UUID>> favouriteIds() {
        return ApiResponse.ok(engagement.favouriteIds(CurrentUser.id()));
    }

    @PutMapping("/favourites/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@PathVariable UUID listingId) {
        engagement.addFavourite(CurrentUser.id(), listingId);
    }

    @DeleteMapping("/favourites/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID listingId) {
        engagement.removeFavourite(CurrentUser.id(), listingId);
    }

    @PostMapping("/listings/{id}/enquiries")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MyEnquiryDto> enquire(@PathVariable UUID id, @Valid @RequestBody EnquiryRequest req) {
        return ApiResponse.ok(engagement.enquire(CurrentUser.id(), id, req));
    }

    @PostMapping("/listings/{id}/test-drives")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MyTestDriveDto> testDrive(@PathVariable UUID id, @Valid @RequestBody TestDriveBody req) {
        return ApiResponse.ok(engagement.requestTestDrive(CurrentUser.id(), id, req));
    }

    @GetMapping("/me/enquiries")
    public ApiResponse<List<MyEnquiryDto>> myEnquiries() {
        return ApiResponse.ok(engagement.myEnquiries(CurrentUser.id()));
    }

    @GetMapping("/me/test-drives")
    public ApiResponse<List<MyTestDriveDto>> myTestDrives() {
        return ApiResponse.ok(engagement.myTestDrives(CurrentUser.id()));
    }

    @PostMapping("/me/test-drives/{id}/cancel")
    public ApiResponse<MyTestDriveDto> cancel(@PathVariable UUID id) {
        return ApiResponse.ok(engagement.cancelTestDrive(CurrentUser.id(), id));
    }
}
