package com.autohive.listings.dto;

import com.autohive.listings.domain.ListingStatus;
import com.autohive.vehicles.domain.BodyType;
import com.autohive.vehicles.domain.FuelType;
import com.autohive.vehicles.domain.ImageKind;
import com.autohive.vehicles.domain.Provenance;
import com.autohive.vehicles.domain.Transmission;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Public API shapes for sale listings. Never contains private seller data (email, phone, registration number). */
public final class ListingDtos {
    private ListingDtos() {}

    public record Attribution(String author, String license, String licenseUrl, String sourceUrl) {}

    public record ImageDto(UUID id, String url, String thumbUrl, ImageKind kind, boolean representative, Attribution attribution) {}

    public record SellerCard(UUID id, String name, String type, boolean demo, String city) {}

    public record TrustSummary(int verified, int sellerProvided) {}

    public record ListingSummary(
            UUID id, String title, String brand, String brandSlug, String model, String variant, BodyType bodyType, int year, int km,
            FuelType fuel, Transmission transmission, int owners, String city, String locality, BigDecimal price, Instant publishedAt,
            boolean featured, boolean demo, ImageDto cover, SellerCard seller, TrustSummary trust) {}

    public record Specs(Integer engineCc, BigDecimal mileageKmpl, Integer powerPs, int seats, List<String> safetyFeatures, List<String> features) {}

    public record TrustFactDto(String key, String label, Provenance provenance, String value) {}

    public record ListingDetail(
            ListingSummary summary, String description, String colour, String registrationRto, int registrationYear, Specs specs,
            List<ImageDto> images, List<TrustFactDto> trust, String conditionNotes, int viewCount, Integer inspectionScore) {}

    public record BrandDto(UUID id, String name, String slug, boolean popular, long listingCount) {}

    public record ModelDto(UUID id, String name, String slug, BodyType bodyType) {}

    public record VariantDto(UUID id, String name, FuelType fuel, Transmission transmission, Integer engineCc, BigDecimal mileageKmpl,
                             Integer powerPs, int seats) {}

    public record CityCount(String city, long count) {}

    public record BudgetBucket(String label, BigDecimal min, BigDecimal max, long count) {}

    public record MediaDto(String url, String thumbUrl, String alt, Attribution attribution) {}

    public record HomeStats(long activeListings, long rentalListings, int brands, int cities) {}

    public record HomeDto(MediaDto hero, List<ListingSummary> featured, List<ListingSummary> recent, List<BrandDto> brands,
                          List<BudgetBucket> budgets, List<CityCount> cities, HomeStats stats, List<Object> popularRentals) {}

    public record CreditDto(String author, String license, String licenseUrl, String sourceUrl, String subject) {}

    public record CompareDto(List<ListingDetail> items) {}

    public record ListingFilter(
            String q, List<String> brands, String model, BigDecimal minPrice, BigDecimal maxPrice, Integer minYear, Integer maxYear,
            Integer maxKm, List<FuelType> fuels, List<Transmission> transmissions, List<BodyType> bodyTypes, Integer maxOwners,
            String city, String sort) {}
}
