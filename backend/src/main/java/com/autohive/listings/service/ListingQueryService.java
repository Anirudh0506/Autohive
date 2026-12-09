package com.autohive.listings.service;

import com.autohive.common.exception.AppException;
import com.autohive.config.AppProperties;
import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.domain.SaleListing;
import com.autohive.listings.domain.SiteMedia;
import com.autohive.listings.dto.ListingDtos.Attribution;
import com.autohive.listings.dto.ListingDtos.BrandDto;
import com.autohive.listings.dto.ListingDtos.BudgetBucket;
import com.autohive.listings.dto.ListingDtos.CityCount;
import com.autohive.listings.dto.ListingDtos.CreditDto;
import com.autohive.listings.dto.ListingDtos.HomeDto;
import com.autohive.listings.dto.ListingDtos.HomeStats;
import com.autohive.listings.dto.ListingDtos.ListingDetail;
import com.autohive.listings.dto.ListingDtos.ListingFilter;
import com.autohive.listings.dto.ListingDtos.ListingSummary;
import com.autohive.listings.dto.ListingDtos.MediaDto;
import com.autohive.listings.repo.SaleListingRepository;
import com.autohive.listings.repo.SiteMediaRepository;
import com.autohive.rentals.service.RentalQueryService;
import com.autohive.vehicles.domain.VehicleImage;
import com.autohive.vehicles.repo.VehicleBrandRepository;
import com.autohive.vehicles.repo.VehicleImageRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ListingQueryService {

    private static final int MAX_PAGE_SIZE = 48;
    private static final Map<String, BigDecimal[]> BUDGETS = new LinkedHashMap<>();

    static {
        BUDGETS.put("Under ₹3 lakh", new BigDecimal[] {BigDecimal.ZERO, new BigDecimal("300000")});
        BUDGETS.put("₹3 – 6 lakh", new BigDecimal[] {new BigDecimal("300000"), new BigDecimal("600000")});
        BUDGETS.put("₹6 – 10 lakh", new BigDecimal[] {new BigDecimal("600000"), new BigDecimal("1000000")});
        BUDGETS.put("₹10 – 15 lakh", new BigDecimal[] {new BigDecimal("1000000"), new BigDecimal("1500000")});
        BUDGETS.put("₹15 – 25 lakh", new BigDecimal[] {new BigDecimal("1500000"), new BigDecimal("2500000")});
        BUDGETS.put("Above ₹25 lakh", new BigDecimal[] {new BigDecimal("2500000"), null});
    }

    private final SaleListingRepository listings;
    private final ListingMapper mapper;
    private final SiteMediaRepository media;
    private final VehicleBrandRepository brands;
    private final VehicleImageRepository images;
    private final RentalQueryService rentals;

    public ListingQueryService(SaleListingRepository listings, ListingMapper mapper, SiteMediaRepository media,
                               VehicleBrandRepository brands, VehicleImageRepository images, RentalQueryService rentals) {
        this.listings = listings;
        this.mapper = mapper;
        this.media = media;
        this.brands = brands;
        this.images = images;
        this.rentals = rentals;
    }

    public Page<ListingSummary> search(ListingFilter filter, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sortFor(filter.sort()));
        Page<SaleListing> result = listings.findAll(ListingSpecifications.publicSearch(filter), pageable);
        return new org.springframework.data.domain.PageImpl<>(mapper.toSummaries(result.getContent()), pageable, result.getTotalElements());
    }

    /** relevance = featured first, then newest. (Text relevance ranking arrives with the search engine upgrade.) */
    static Sort sortFor(String sort) {
        Sort tie = Sort.by(Sort.Direction.DESC, "id");
        if (sort == null) {
            sort = "relevance";
        }
        return switch (sort) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "askingPrice").and(tie);
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "askingPrice").and(tie);
            case "newest" -> Sort.by(Sort.Direction.DESC, "publishedAt").and(tie);
            case "relevance" -> Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("publishedAt")).and(tie);
            default -> throw new AppException(com.autohive.common.exception.ErrorCode.VALIDATION_FAILED, "Unknown sort: " + sort);
        };
    }

    @Transactional
    public ListingDetail detail(UUID id) {
        SaleListing l = listings.findAllWithVehicle(List.of(id)).stream().findFirst()
                .filter(x -> x.getStatus() == ListingStatus.ACTIVE).orElseThrow(() -> AppException.notFound("Listing"));
        listings.incrementViews(id);
        return mapper.toDetail(l);
    }

    /** Detail for an owner or admin regardless of status. Does not count a view. */
    public ListingDetail detailForOwner(SaleListing l) {
        return mapper.toDetail(l);
    }

    public List<ListingSummary> similar(UUID id, int limit) {
        SaleListing base = listings.findAllWithVehicle(List.of(id)).stream().findFirst()
                .filter(x -> x.getStatus() == ListingStatus.ACTIVE).orElseThrow(() -> AppException.notFound("Listing"));
        BigDecimal price = base.getAskingPrice();
        var model = base.getVehicle().getVariant().getModel();
        ListingFilter f = new ListingFilter(null, null, null, price.multiply(new BigDecimal("0.75")), price.multiply(new BigDecimal("1.3")),
                null, null, null, null, null, List.of(model.getBodyType()), null, null, "relevance");
        return search(f, 0, limit + 1).getContent().stream().filter(s -> !s.id().equals(id)).limit(limit).toList();
    }

    public List<ListingDetail> compare(List<UUID> ids) {
        if (ids.size() < 2 || ids.size() > 3) {
            throw new AppException(com.autohive.common.exception.ErrorCode.VALIDATION_FAILED, "Compare 2 or 3 cars");
        }
        Map<UUID, SaleListing> byId = listings.findAllWithVehicle(ids).stream()
                .filter(l -> l.getStatus() == ListingStatus.ACTIVE).collect(Collectors.toMap(SaleListing::getId, l -> l));
        List<ListingDetail> out = new ArrayList<>();
        for (UUID id : ids) {
            SaleListing l = byId.get(id);
            if (l == null) {
                throw AppException.notFound("Listing " + id);
            }
            out.add(mapper.toDetail(l));
        }
        return out;
    }

    public List<BrandDto> brandsWithCounts(boolean popularOnly) {
        Map<String, Long> counts = new HashMap<>();
        listings.brandCounts().forEach(r -> counts.put((String) r[0], (Long) r[1]));
        return brands.findAllByOrderByDisplayOrderAscNameAsc().stream()
                .filter(b -> !popularOnly || b.isPopular())
                .map(b -> new BrandDto(b.getId(), b.getName(), b.getSlug(), b.isPopular(), counts.getOrDefault(b.getSlug(), 0L))).toList();
    }

    public List<CityCount> cities() {
        return listings.cityCounts().stream().map(r -> new CityCount((String) r[0], (Long) r[1])).toList();
    }

    public HomeDto home() {
        MediaDto hero = media.findById("home_hero").map(this::mediaDto).orElse(null);
        List<ListingSummary> featured = search(new ListingFilter(null, null, null, null, null, null, null, null, null, null, null, null,
                null, "relevance"), 0, 8).getContent();
        List<ListingSummary> recent = search(new ListingFilter(null, null, null, null, null, null, null, null, null, null, null, null,
                null, "newest"), 0, 8).getContent();
        List<BudgetBucket> budgets = BUDGETS.entrySet().stream()
                .map(e -> new BudgetBucket(e.getKey(), e.getValue()[0], e.getValue()[1], listings.countInBudget(e.getValue()[0], e.getValue()[1])))
                .toList();
        List<CityCount> cities = cities();
        List<BrandDto> popular = brandsWithCounts(true);
        HomeStats stats = new HomeStats(listings.countActive(), rentals.countActive(), popular.size(), cities.size());
        return new HomeDto(hero, featured, recent, popular, budgets, cities.stream().limit(8).toList(), stats,
                new ArrayList<>(rentals.featured(6)));
    }

    /** Every externally sourced photograph with author and licence, for the public credits page. */
    public List<CreditDto> credits() {
        List<CreditDto> out = new ArrayList<>();
        media.findAll().forEach(m -> out.add(new CreditDto(m.getAuthor(), m.getLicense(), m.getLicenseUrl(), m.getSourceUrl(), "Home page image")));
        Map<String, VehicleImage> distinct = new LinkedHashMap<>();
        for (VehicleImage i : images.findAttributed()) {
            if (i.getSourceUrl() != null) {
                distinct.putIfAbsent(i.getSourceUrl(), i);
            }
        }
        distinct.values().forEach(i -> out.add(new CreditDto(i.getAuthor(), i.getLicense(), i.getLicenseUrl(), i.getSourceUrl(), "Vehicle photo")));
        return out;
    }

    private MediaDto mediaDto(SiteMedia m) {
        return new MediaDto(m.getUrl(), m.getThumbUrl(), m.getAlt(), new Attribution(m.getAuthor(), m.getLicense(), m.getLicenseUrl(), m.getSourceUrl()));
    }

    @SuppressWarnings("unused")
    private AppProperties unusedProps;
}
