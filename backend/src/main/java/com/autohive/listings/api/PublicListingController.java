package com.autohive.listings.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.listings.dto.ListingDtos.BrandDto;
import com.autohive.listings.dto.ListingDtos.CityCount;
import com.autohive.listings.dto.ListingDtos.CreditDto;
import com.autohive.listings.dto.ListingDtos.HomeDto;
import com.autohive.listings.dto.ListingDtos.ListingDetail;
import com.autohive.listings.dto.ListingDtos.ListingFilter;
import com.autohive.listings.dto.ListingDtos.ListingSummary;
import com.autohive.listings.service.ListingQueryService;
import com.autohive.vehicles.domain.BodyType;
import com.autohive.vehicles.domain.FuelType;
import com.autohive.vehicles.domain.Transmission;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Buy: browse")
@RestController
@RequestMapping("/api/v1")
public class PublicListingController {

    private final ListingQueryService queries;

    public PublicListingController(ListingQueryService queries) {
        this.queries = queries;
    }

    @GetMapping("/listings")
    public ApiResponse<List<ListingSummary>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<String> brand,
            @RequestParam(required = false) String model,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer minYear,
            @RequestParam(required = false) Integer maxYear,
            @RequestParam(required = false) Integer maxKm,
            @RequestParam(required = false) List<String> fuel,
            @RequestParam(required = false) List<String> transmission,
            @RequestParam(required = false) List<String> bodyType,
            @RequestParam(required = false) Integer maxOwners,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        var filter = new ListingFilter(q, brand, model, minPrice, maxPrice, minYear, maxYear, maxKm,
                enums(fuel, FuelType::valueOf, "fuel"), enums(transmission, Transmission::valueOf, "transmission"),
                enums(bodyType, BodyType::valueOf, "bodyType"), maxOwners, city, sort);
        return ApiResponse.page(queries.search(filter, page, size));
    }

    @GetMapping("/listings/{id}")
    public ApiResponse<ListingDetail> detail(@PathVariable UUID id) {
        return ApiResponse.ok(queries.detail(id));
    }

    @GetMapping("/listings/{id}/similar")
    public ApiResponse<List<ListingSummary>> similar(@PathVariable UUID id, @RequestParam(defaultValue = "4") int limit) {
        return ApiResponse.ok(queries.similar(id, Math.min(Math.max(limit, 1), 12)));
    }

    @GetMapping("/listings/compare")
    public ApiResponse<List<ListingDetail>> compare(@RequestParam List<UUID> ids) {
        return ApiResponse.ok(queries.compare(ids));
    }

    @GetMapping("/home")
    public ApiResponse<HomeDto> home() {
        return ApiResponse.ok(queries.home());
    }

    @GetMapping("/credits")
    public ApiResponse<List<CreditDto>> credits() {
        return ApiResponse.ok(queries.credits());
    }

    @GetMapping("/catalogue/cities")
    public ApiResponse<List<CityCount>> cities() {
        return ApiResponse.ok(queries.cities());
    }

    @GetMapping("/catalogue/brands")
    public ApiResponse<List<BrandDto>> brands(@RequestParam(defaultValue = "false") boolean popularOnly) {
        return ApiResponse.ok(queries.brandsWithCounts(popularOnly));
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

    @SuppressWarnings("unused")
    private static final ErrorCode UNUSED = ErrorCode.VALIDATION_FAILED;
}
