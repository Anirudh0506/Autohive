package com.autohive.users.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.UserStatus;
import com.autohive.users.dto.UserDto;
import com.autohive.users.service.AdminUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin: Users")
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService admin;

    public AdminUserController(AdminUserService admin) {
        this.admin = admin;
    }

    @GetMapping
    public ApiResponse<List<UserDto>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.page(admin.search(q, role, status, pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserDto> get(@PathVariable UUID id) {
        return ApiResponse.ok(admin.get(id));
    }

    @PostMapping("/{id}/roles/{role}")
    public ApiResponse<UserDto> grant(@PathVariable UUID id, @PathVariable Role role) {
        return ApiResponse.ok(admin.grantRole(id, role));
    }

    @DeleteMapping("/{id}/roles/{role}")
    public ApiResponse<UserDto> revoke(@PathVariable UUID id, @PathVariable Role role) {
        return ApiResponse.ok(admin.revokeRole(id, role));
    }

    @PostMapping("/{id}/suspend")
    public ApiResponse<UserDto> suspend(@PathVariable UUID id) {
        return ApiResponse.ok(admin.suspend(id));
    }

    @PostMapping("/{id}/reactivate")
    public ApiResponse<UserDto> reactivate(@PathVariable UUID id) {
        return ApiResponse.ok(admin.reactivate(id));
    }

    @PostMapping("/{id}/applications/{capability}/approve")
    public ApiResponse<UserDto> approve(@PathVariable UUID id, @PathVariable Role capability) {
        return ApiResponse.ok(admin.decideApplication(id, capability, true));
    }

    @PostMapping("/{id}/applications/{capability}/reject")
    public ApiResponse<UserDto> reject(@PathVariable UUID id, @PathVariable Role capability) {
        return ApiResponse.ok(admin.decideApplication(id, capability, false));
    }
}
