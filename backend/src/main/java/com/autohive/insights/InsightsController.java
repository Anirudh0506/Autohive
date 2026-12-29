package com.autohive.insights;
import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.insights.PriceInsightService.PriceHint;
import com.autohive.insights.RecommendationService.Recommendations;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
@Tag(name = "Insights")
@RestController
@RequestMapping("/api/v1/insights")
public class InsightsController {
    private final PriceInsightService prices;
    private final RecommendationService recommendations;
    public InsightsController(PriceInsightService prices, RecommendationService recommendations) {
        this.prices = prices;
        this.recommendations = recommendations;
    }
    @GetMapping("/price-hint")
    public ApiResponse<PriceHint> priceHint(@RequestParam UUID modelId, @RequestParam int year) {
        return ApiResponse.ok(prices.hint(CurrentUser.id(), modelId, year));
    }
    @GetMapping("/recommendations")
    public ApiResponse<Recommendations> recommendations(@RequestParam(defaultValue = "8") int limit) {
        return ApiResponse.ok(recommendations.forUser(CurrentUser.id(), limit));
    }
}
