package com.autohive.reviews.api;
import com.autohive.common.api.ApiResponse;
import com.autohive.common.security.CurrentUser;
import com.autohive.reviews.service.ReviewService;
import com.autohive.reviews.service.ReviewService.ReviewDto;
import com.autohive.reviews.service.ReviewService.ReviewSummary;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
@Tag(name = "Rent: reviews")
@RestController
public class ReviewController {
    public record CreateReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {}
    private final ReviewService service;
    public ReviewController(ReviewService service) {
        this.service = service;
    }
    @GetMapping("/api/v1/rentals/{id}/reviews")
    public ApiResponse<ReviewSummary> forRental(@PathVariable UUID id, @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(service.forRental(id, size));
    }
    @PostMapping("/api/v1/bookings/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReviewDto> create(@PathVariable UUID id, @Valid @RequestBody CreateReviewRequest req) {
        return ApiResponse.ok(service.create(CurrentUser.id(), id, req.rating(), req.comment()));
    }
    @GetMapping("/api/v1/bookings/{id}/review")
    public ApiResponse<ReviewDto> mine(@PathVariable UUID id) {
        return ApiResponse.ok(service.mine(CurrentUser.id(), id));
    }
}
