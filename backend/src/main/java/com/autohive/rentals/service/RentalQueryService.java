package com.autohive.rentals.service;

import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.config.BusinessRulesProperties;
import com.autohive.listings.dto.ListingDtos.ImageDto;
import com.autohive.listings.dto.ListingDtos.Specs;
import com.autohive.listings.service.ListingMapper;
import com.autohive.rentals.domain.RentalListing;
import com.autohive.rentals.domain.RentalLocation;
import com.autohive.rentals.domain.RentalStatus;
import com.autohive.rentals.dto.RentalDtos.CancellationTierDto;
import com.autohive.rentals.dto.RentalDtos.LocationDto;
import com.autohive.rentals.dto.RentalDtos.PartnerCard;
import com.autohive.rentals.dto.RentalDtos.QuoteDto;
import com.autohive.rentals.dto.RentalDtos.RentalDetail;
import com.autohive.rentals.dto.RentalDtos.RentalFilter;
import com.autohive.rentals.dto.RentalDtos.RentalSummary;
import com.autohive.rentals.dto.RentalDtos.UnavailableRange;
import com.autohive.rentals.repo.AvailabilityStore;
import com.autohive.rentals.repo.RentalListingRepository;
import com.autohive.rentals.repo.RentalLocationRepository;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.User;
import com.autohive.users.repo.UserRepository;
import com.autohive.vehicles.domain.Vehicle;
import com.autohive.vehicles.domain.VehicleImage;
import com.autohive.vehicles.domain.VehicleVariant;
import com.autohive.vehicles.repo.VehicleImageRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public rental discovery: availability-aware search, details, calendar and price quotes. */
@Service
@Transactional(readOnly = true)
public class RentalQueryService {

    private final RentalListingRepository rentals;
    private final RentalLocationRepository locations;
    private final VehicleImageRepository images;
    private final UserRepository users;
    private final AvailabilityStore availability;
    private final RentalPricing pricing;
    private final ListingMapper listingMapper;
    private final BusinessRulesProperties rules;
    private final Clock clock;

    public RentalQueryService(RentalListingRepository rentals, RentalLocationRepository locations, VehicleImageRepository images, UserRepository users,
                              AvailabilityStore availability, RentalPricing pricing, ListingMapper listingMapper, BusinessRulesProperties rules, Clock clock) {
        this.rentals = rentals;
        this.locations = locations;
        this.images = images;
        this.users = users;
        this.availability = availability;
        this.pricing = pricing;
        this.listingMapper = listingMapper;
        this.rules = rules;
        this.clock = clock;
    }

    public long countActive() {
        return rentals.countByStatus(RentalStatus.ACTIVE);
    }

    public List<RentalSummary> featured(int limit) {
        Page<RentalListing> p = rentals.findAll(activeSpec(), PageRequest.of(0, limit, Sort.by(Sort.Order.desc("featured"), Sort.Order.asc("dailyPrice"))));
        return summaries(p.getContent());
    }

    /**
     * Only vehicles that are free for the whole window are returned (no blackout, no confirmed booking, no live payment hold).
     * Without dates it lists everything active. Booking still re-checks availability transactionally.
     */
    public Page<RentalSummary> search(RentalFilter f, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 48), sortFor(f.sort()));
        Set<UUID> unavailable = Set.of();
        if (f.from() != null && f.to() != null) {
            if (!f.to().isAfter(f.from())) {
                throw AppException.fieldError("to", "Return time must be after pickup time");
            }
            unavailable = availability.unavailableListingIds(f.from(), f.to(), clock.instant());
        }
        Page<RentalListing> p = rentals.findAll(activeSpec().and(filterSpec(f, unavailable)), pageable);
        return new PageImpl<>(summaries(p.getContent()), pageable, p.getTotalElements());
    }

    private static Sort sortFor(String sort) {
        Sort tie = Sort.by(Sort.Direction.DESC, "id");
        String s = sort == null ? "relevance" : sort;
        return switch (s) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "dailyPrice").and(tie);
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "dailyPrice").and(tie);
            case "relevance" -> Sort.by(Sort.Order.desc("featured"), Sort.Order.asc("dailyPrice")).and(tie);
            default -> throw new AppException(ErrorCode.VALIDATION_FAILED, "Unknown sort: " + s);
        };
    }

    private static Specification<RentalListing> activeSpec() {
        return (root, q, cb) -> cb.equal(root.get("status"), RentalStatus.ACTIVE);
    }

    @SuppressWarnings("unchecked")
    private static Specification<RentalListing> filterSpec(RentalFilter f, Set<UUID> unavailable) {
        return (root, query, cb) -> {
            boolean counting = query.getResultType() == Long.class || query.getResultType() == long.class;
            Join<RentalListing, Vehicle> v;
            Join<Vehicle, VehicleVariant> var;
            Join<VehicleVariant, com.autohive.vehicles.domain.VehicleModel> model;
            if (counting) {
                v = root.join("vehicle");
                var = v.join("variant");
                model = var.join("model");
            } else {
                v = (Join<RentalListing, Vehicle>) (Object) root.fetch("vehicle", JoinType.INNER);
                var = (Join<Vehicle, VehicleVariant>) (Object) v.fetch("variant", JoinType.INNER);
                model = (Join<VehicleVariant, com.autohive.vehicles.domain.VehicleModel>) (Object) var.fetch("model", JoinType.INNER);
                model.fetch("brand", JoinType.INNER);
            }
            List<Predicate> p = new ArrayList<>();
            if (f.city() != null && !f.city().isBlank()) {
                p.add(cb.equal(cb.lower(root.get("city")), f.city().trim().toLowerCase(Locale.ROOT)));
            }
            if (!unavailable.isEmpty()) {
                p.add(cb.not(root.get("id").in(unavailable)));
            }
            if (f.categories() != null && !f.categories().isEmpty()) {
                p.add(model.get("bodyType").in(f.categories()));
            }
            if (f.fuels() != null && !f.fuels().isEmpty()) {
                p.add(var.get("fuelType").in(f.fuels()));
            }
            if (f.transmissions() != null && !f.transmissions().isEmpty()) {
                p.add(var.get("transmission").in(f.transmissions()));
            }
            if (f.minSeats() != null) {
                p.add(cb.greaterThanOrEqualTo(var.get("seats"), f.minSeats().shortValue()));
            }
            if (f.minPrice() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("dailyPrice"), f.minPrice()));
            }
            if (f.maxPrice() != null) {
                p.add(cb.lessThanOrEqualTo(root.get("dailyPrice"), f.maxPrice()));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    public RentalDetail detail(UUID id) {
        RentalListing r = loadActive(id);
        return detailOf(r);
    }

    public RentalDetail detailOf(RentalListing r) {
        Vehicle v = r.getVehicle();
        VehicleVariant var = v.getVariant();
        List<VehicleImage> imgs = images.findByVehicleIdOrderByPosition(v.getId());
        Specs specs = new Specs(var.getEngineCc(), var.getMileageKmpl(), var.getPowerPs(), var.getSeats(), var.getSafetyFeatures(), var.getFeatures());
        List<CancellationTierDto> tiers = rules.rental().cancellationTiers().stream()
                .map(t -> new CancellationTierDto(t.minHoursBeforePickup(), t.refundPercent())).toList();
        return new RentalDetail(summaries(List.of(r)).get(0), r.getDescription(), r.getExcessKmRate(), r.getFuelPolicy(), r.getInsuranceInfo(),
                r.getPickupInstructions(), r.getMinDurationHours(), r.getMaxDurationDays(), r.getMinNoticeHours(), r.getWeeklyDiscountPct(), tiers,
                locationDtos(r.getId()), imgs.stream().map(listingMapper::image).toList(), specs, v.getColour());
    }

    public QuoteDto quote(UUID id, Instant start, Instant end) {
        RentalListing r = loadActive(id);
        pricing.validateWindow(r, start, end, clock.instant());
        return pricing.quote(r, start, end);
    }

    /** Dates already taken (blackouts and bookings), for a calendar. */
    public List<UnavailableRange> calendar(UUID id, Instant from, Instant to) {
        loadActive(id);
        Instant now = clock.instant();
        Instant f = from == null ? now : from;
        Instant t = to == null ? f.plus(Duration.ofDays(90)) : to;
        if (!t.isAfter(f) || Duration.between(f, t).toDays() > 400) {
            throw AppException.fieldError("to", "Choose a valid date range (up to 400 days)");
        }
        return availability.unavailableRanges(id, f, t, now).stream().map(r -> new UnavailableRange(r.from(), r.to(), r.reason())).toList();
    }

    // ------------------------------------------------------------------ shared builders

    RentalListing loadActive(UUID id) {
        return rentals.findAllWithVehicle(List.of(id)).stream().findFirst().filter(r -> r.getStatus() == RentalStatus.ACTIVE)
                .orElseThrow(() -> AppException.notFound("Rental"));
    }

    public List<LocationDto> locationDtos(UUID rentalId) {
        return locations.findByRentalListingIdOrderByName(rentalId).stream().map(RentalQueryService::location).toList();
    }

    public static LocationDto location(RentalLocation l) {
        return new LocationDto(l.getId(), l.getName(), l.getAddress(), l.getCity(), l.isPickup(), l.isDropoff());
    }

    public List<RentalSummary> summaries(List<RentalListing> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<UUID> vehicleIds = list.stream().map(r -> r.getVehicle().getId()).toList();
        Map<UUID, List<VehicleImage>> imgs = images.findByVehicleIdInOrderByPosition(vehicleIds).stream().collect(Collectors.groupingBy(VehicleImage::getVehicleId));
        Map<UUID, User> partners = users.findAllById(list.stream().map(RentalListing::getPartnerId).distinct().toList()).stream().collect(Collectors.toMap(User::getId, u -> u));
        return list.stream().map(r -> {
            Vehicle v = r.getVehicle();
            VehicleVariant var = v.getVariant();
            var model = var.getModel();
            List<VehicleImage> vi = imgs.getOrDefault(v.getId(), List.of());
            VehicleImage cover = vi.stream().filter(VehicleImage::isCover).findFirst().or(() -> vi.stream().min(Comparator.comparingInt(VehicleImage::getPosition))).orElse(null);
            ImageDto coverDto = cover == null ? null : listingMapper.image(cover);
            return new RentalSummary(r.getId(), r.getTitle(), model.getBrand().getName(), model.getName(), model.getBodyType(), var.getFuelType(), var.getTransmission(),
                    var.getSeats(), v.getManufactureYear(), r.getCity(), r.getDailyPrice(), r.getHourlyPrice(), r.getSecurityDeposit(), r.getKmAllowancePerDay(),
                    r.getBookingMode(), r.isFeatured(), r.isDemo(), coverDto, partnerCard(partners.get(r.getPartnerId())), r.getRatingAvg(), r.getReviewCount());
        }).toList();
    }

    public static PartnerCard partnerCard(User u) {
        if (u == null) {
            return new PartnerCard(null, "Host", "INDIVIDUAL", false);
        }
        boolean business = u.hasRole(Role.RENTAL_PARTNER) && u.getProfile().getBusinessName() != null;
        String name = business ? u.getProfile().getBusinessName() : shortName(u.getProfile().getFullName());
        return new PartnerCard(u.getId(), name, business ? "BUSINESS" : "INDIVIDUAL", u.isDemo());
    }

    private static String shortName(String full) {
        String[] p = full.trim().split("\\s+");
        return p.length == 1 ? p[0] : p[0] + " " + p[p.length - 1].charAt(0) + ".";
    }
}
