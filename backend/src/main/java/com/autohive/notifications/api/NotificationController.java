package com.autohive.notifications.api;
import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.notifications.service.NotificationService;
import com.autohive.notifications.service.NotificationService.Inbox;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
@Tag(name = "Notifications")
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service) {
        this.service = service;
    }
    @GetMapping
    public ApiResponse<Inbox> inbox(@RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(service.inbox(CurrentUser.id(), size));
    }
    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unread() {
        return ApiResponse.ok(Map.of("unread", service.unread(CurrentUser.id())));
    }
    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@PathVariable UUID id) {
        service.markRead(CurrentUser.id(), id);
    }
    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll() {
        service.markAllRead(CurrentUser.id());
    }
}
