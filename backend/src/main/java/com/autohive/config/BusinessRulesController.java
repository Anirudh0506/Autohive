package com.autohive.config;

import com.autohive.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only view of commercial rules so the UI never hardcodes them. Values are development assumptions. */
@Tag(name = "Config")
@RestController
@RequestMapping("/api/v1/config")
public class BusinessRulesController {

    public record View(BusinessRulesProperties.Rental rental, BusinessRulesProperties.Resale resale, String disclaimer) {}

    private final BusinessRulesProperties rules;

    public BusinessRulesController(BusinessRulesProperties rules) {
        this.rules = rules;
    }

    @GetMapping("/business-rules")
    public ApiResponse<View> get() {
        return ApiResponse.ok(new View(
                rules.rental(),
                rules.resale(),
                "Tax rates, fees and refund tiers are configurable development assumptions and require business and legal validation before production."));
    }
}
