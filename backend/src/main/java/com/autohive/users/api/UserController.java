package com.autohive.users.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.common.storage.StorageService.PresignedUpload;
import com.autohive.users.dto.BusinessApplicationRequest;
import com.autohive.users.dto.ChangePasswordRequest;
import com.autohive.users.dto.DeactivateRequest;
import com.autohive.users.dto.PhotoConfirmRequest;
import com.autohive.users.dto.PhotoUploadRequest;
import com.autohive.users.dto.UpdateProfileRequest;
import com.autohive.users.dto.UserDto;
import com.autohive.users.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Users")
@RestController
@RequestMapping("/api/v1/users/me")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public ApiResponse<UserDto> me() {
        return ApiResponse.ok(users.getMe(CurrentUser.id()));
    }

    @PatchMapping
    public ApiResponse<UserDto> update(@Valid @RequestBody UpdateProfileRequest req) {
        return ApiResponse.ok(users.updateProfile(CurrentUser.id(), req));
    }

    @PostMapping("/photo/upload-url")
    public ApiResponse<PresignedUpload> photoUploadUrl(@Valid @RequestBody PhotoUploadRequest req) {
        return ApiResponse.ok(users.requestPhotoUpload(CurrentUser.id(), req));
    }

    @PostMapping("/photo/confirm")
    public ApiResponse<UserDto> confirmPhoto(@Valid @RequestBody PhotoConfirmRequest req) {
        return ApiResponse.ok(users.confirmPhoto(CurrentUser.id(), req));
    }

    @PostMapping("/roles/seller")
    public ApiResponse<UserDto> becomeSeller() {
        return ApiResponse.ok(users.becomeSeller(CurrentUser.id()));
    }

    @PostMapping("/roles/dealer")
    public ApiResponse<UserDto> applyDealer(@Valid @RequestBody BusinessApplicationRequest req) {
        return ApiResponse.ok(users.applyForDealer(CurrentUser.id(), req));
    }

    @PostMapping("/roles/rental-partner")
    public ApiResponse<UserDto> applyRentalPartner(@Valid @RequestBody BusinessApplicationRequest req) {
        return ApiResponse.ok(users.applyForRentalPartner(CurrentUser.id(), req));
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        users.changePassword(CurrentUser.id(), req);
    }

    @PostMapping("/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@Valid @RequestBody DeactivateRequest req) {
        users.deactivate(CurrentUser.id(), req.password());
    }
}
