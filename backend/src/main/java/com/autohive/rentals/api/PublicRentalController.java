package com.autohive.rentals.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.common.exception.AppException;
import com.autohive.rentals.dto.RentalDtos.QuoteDto;
import com.autohive.rentals.dto.RentalDtos.QuoteRequest;
import com.autohive.rentals.dto.RentalDtos.RentalDetail;
import com.autohive.rentals.dto.RentalDtos.RentalFilter;
import com.autohive.rentals.dto.RentalDtos.RentalSummary;
import com.autohive.rentals.dto.RentalDtos.UnavailableRange;
import com.autohive.rentals.service.RentalQueryService;
import com.autohive.vehicles.domain.BodyType;
import com.autohive.vehicles.domain.FuelType;
import com.autohive.vehicles.domain.Transmission;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Rent: browse")
@RestController
@RequestMapping("/api/v1/rentals")
public class PublicRentalController {

    private final RentalQueryService queries;

    public PublicRentalController(RentalQueryService queries) {
        this.queries = queries;
    }

    @GetMapping
    public ApiResponse<List<RentalSummary>> search(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) List<String> category,
            @RequestParam(required = false) List<String> fuel,
            @RequestParam(required = false) List<String> transmission,
            @RequestParam(required = false) Integer seats,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        var f = new RentalFilter(city, from, to, enums(category, BodyType::valueOf, "category"), enums(fuel, FuelType::valueOf, "fuel"),
                enums(transmission, Transmission::valueOf, "transmission"), seats, minPrice, maxPrice, sort);
        return ApiResponse.page(queries.search(f, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<RentalDetail> detail(@PathVariable UUID id) {
        return ApiResponse.ok(queries.detail(id));
    }

    @GetMapping("/{id}/availability")
    public ApiResponse<List<UnavailableRange>> availability(@PathVariable UUID id, @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
        return ApiResponse.ok(queries.calendar(id, from, to));
    }

    @PostMapping("/{id}/quote")
    public ApiResponse<QuoteDto> quote(@PathVariable UUID id, @Valid @RequestBody QuoteRequest req) {
        return ApiResponse.ok(queries.quote(id, req.startAt(), req.endAt()));
    }

    private static <E> List<E> enums(List<String> raw, Function<String, E> parse, String name) {
        if (raw == null) {
            return null;
        }
        try {
            return raw.stream().map(s -> parse.apply(s.trim().toUpperCase())).toList();
        } catch (IllegalArgumentException e) {
            throw AppException.fieldError(name, "Invalid " + name + " value");
        }
    }
}
