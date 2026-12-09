package com.autohive.payments.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.payments.service.PaymentService;
import com.autohive.payments.service.PaymentService.PaymentView;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Payments")
@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    public record InitiateRequest(@NotNull UUID bookingId) {}

    public record VerifyRequest(@NotBlank String orderId, @NotBlank String paymentId, @NotBlank String signature) {}

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    /** Tells the UI whether payments are simulated, so a visible notice can be shown. */
    @GetMapping("/config")
    public ApiResponse<Map<String, Object>> config() {
        return ApiResponse.ok(Map.of("gateway", payments.mode(), "simulated", payments.simulated(),
                "notice", payments.simulated() ? "Payments are simulated in this environment. No money is charged." : ""));
    }

    @PostMapping("/initiate")
    public ApiResponse<PaymentView> initiate(@Valid @RequestBody InitiateRequest req) {
        return ApiResponse.ok(payments.initiate(CurrentUser.id(), req.bookingId()));
    }

    /** The result of checkout. The server re-verifies the gateway signature itself, whatever the browser claims. */
    @PostMapping("/{id}/verify")
    public ApiResponse<PaymentView> verify(@PathVariable UUID id, @Valid @RequestBody VerifyRequest req) {
        return ApiResponse.ok(payments.verify(CurrentUser.id(), id, req.orderId(), req.paymentId(), req.signature()));
    }

    /** Development adapter only. Returns 403 for real gateways. */
    @PostMapping("/{id}/dev/simulate")
    public ApiResponse<PaymentView> simulate(@PathVariable UUID id) {
        return ApiResponse.ok(payments.simulate(CurrentUser.id(), id));
    }

    @GetMapping("/{id}")
    public ApiResponse<PaymentView> get(@PathVariable UUID id) {
        return ApiResponse.ok(payments.get(CurrentUser.id(), id));
    }
}
