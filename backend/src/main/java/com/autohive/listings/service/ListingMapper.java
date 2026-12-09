package com.autohive.listings.service;

import com.autohive.listings.domain.SaleListing;
import com.autohive.listings.dto.ListingDtos.Attribution;
import com.autohive.listings.dto.ListingDtos.ImageDto;
import com.autohive.listings.dto.ListingDtos.ListingDetail;
import com.autohive.listings.dto.ListingDtos.ListingSummary;
import com.autohive.listings.dto.ListingDtos.SellerCard;
import com.autohive.listings.dto.ListingDtos.Specs;
import com.autohive.listings.dto.ListingDtos.TrustFactDto;
import com.autohive.listings.dto.ListingDtos.TrustSummary;
import com.autohive.common.storage.StorageService;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.User;
import com.autohive.users.repo.UserRepository;
import com.autohive.vehicles.domain.FactKey;
import com.autohive.vehicles.domain.Provenance;
import com.autohive.vehicles.domain.Vehicle;
import com.autohive.vehicles.domain.VehicleImage;
import com.autohive.vehicles.domain.VehicleTrustFact;
import com.autohive.vehicles.domain.VehicleVariant;
import com.autohive.vehicles.repo.VehicleImageRepository;
import com.autohive.vehicles.repo.VehicleTrustFactRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Builds API views. Batches the image, seller and trust-fact lookups so list pages cost a fixed number of queries. */
@Component
public class ListingMapper {

    private final VehicleImageRepository images;
    private final VehicleTrustFactRepository facts;
    private final UserRepository users;
    private final StorageService storage;

    public ListingMapper(VehicleImageRepository images, VehicleTrustFactRepository facts, UserRepository users, StorageService storage) {
        this.images = images;
        this.facts = facts;
        this.users = users;
        this.storage = storage;
    }

    public List<ListingSummary> toSummaries(List<SaleListing> listings) {
        if (listings.isEmpty()) {
            return List.of();
        }
        List<UUID> vehicleIds = listings.stream().map(l -> l.getVehicle().getId()).toList();
        Map<UUID, List<VehicleImage>> imgs = images.findByVehicleIdInOrderByPosition(vehicleIds).stream()
                .collect(Collectors.groupingBy(VehicleImage::getVehicleId));
        Map<UUID, List<VehicleTrustFact>> fcts = facts.findByVehicles(vehicleIds).stream()
                .collect(Collectors.groupingBy(f -> f.getId().getVehicleId()));
        Map<UUID, User> sellers = users.findAllById(listings.stream().map(SaleListing::getSellerId).distinct().toList()).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        return listings.stream()
                .map(l -> summary(l, imgs.getOrDefault(l.getVehicle().getId(), List.of()),
                        fcts.getOrDefault(l.getVehicle().getId(), List.of()), sellers.get(l.getSellerId())))
                .toList();
    }

    public ListingSummary toSummary(SaleListing l) {
        return toSummaries(List.of(l)).get(0);
    }

    public ListingDetail toDetail(SaleListing l) {
        Vehicle v = l.getVehicle();
        List<VehicleImage> imgs = images.findByVehicleIdOrderByPosition(v.getId());
        List<VehicleTrustFact> fcts = facts.findByVehicle(v.getId());
        User seller = users.findById(l.getSellerId()).orElse(null);
        VehicleVariant var = v.getVariant();
        Specs specs = new Specs(var.getEngineCc(), var.getMileageKmpl(), var.getPowerPs(), var.getSeats(), var.getSafetyFeatures(), var.getFeatures());
        return new ListingDetail(summary(l, imgs, fcts, seller), l.getDescription(), v.getColour(), v.getRegistrationRto(),
                v.getRegistrationYear(), specs, imgs.stream().map(this::image).toList(), trustProfile(fcts), v.getConditionNotes(),
                l.getViewCount(), null);
    }

    public List<TrustFactDto> trustProfile(List<VehicleTrustFact> fcts) {
        Map<String, VehicleTrustFact> byKey = new HashMap<>();
        fcts.forEach(f -> byKey.put(f.getId().getFactKey(), f));
        return java.util.Arrays.stream(FactKey.values()).map(k -> {
            VehicleTrustFact f = byKey.get(k.name());
            return f == null
                    ? new TrustFactDto(k.name(), k.label(), Provenance.UNAVAILABLE, null)
                    : new TrustFactDto(k.name(), k.label(), f.getProvenance(), f.getValue());
        }).toList();
    }

    public ImageDto image(VehicleImage i) {
        String url = i.getUrl();
        String thumb = i.getThumbUrl();
        Attribution attr = i.getSourceUrl() == null && i.getAuthor() == null ? null
                : new Attribution(i.getAuthor(), i.getLicense(), i.getLicenseUrl(), i.getSourceUrl());
        return new ImageDto(i.getId(), url, thumb, i.getKind(), i.isRepresentative(), attr);
    }

    public SellerCard sellerCard(User u) {
        if (u == null) {
            return new SellerCard(null, "Seller", "INDIVIDUAL", false, null);
        }
        boolean dealer = u.hasRole(Role.DEALER) && u.getProfile().getBusinessName() != null;
        String name = dealer ? u.getProfile().getBusinessName() : shortName(u.getProfile().getFullName());
        return new SellerCard(u.getId(), name, dealer ? "DEALER" : "INDIVIDUAL", u.isDemo(), u.getProfile().getCity());
    }

    /** "Ravi Kumar" becomes "Ravi K." so full names of private individuals are not published. */
    static String shortName(String full) {
        String[] p = full.trim().split("\\s+");
        return p.length == 1 ? p[0] : p[0] + " " + p[p.length - 1].charAt(0) + ".";
    }

    private ListingSummary summary(SaleListing l, List<VehicleImage> imgs, List<VehicleTrustFact> fcts, User seller) {
        Vehicle v = l.getVehicle();
        VehicleVariant var = v.getVariant();
        var model = var.getModel();
        VehicleImage cover = imgs.stream().filter(VehicleImage::isCover).findFirst()
                .or(() -> imgs.stream().min(Comparator.comparingInt(VehicleImage::getPosition))).orElse(null);
        int verified = (int) fcts.stream().filter(f -> f.getProvenance() == Provenance.VERIFIED).count();
        int provided = (int) fcts.stream().filter(f -> f.getProvenance() == Provenance.SELLER_PROVIDED).count();
        return new ListingSummary(l.getId(), l.getTitle(), model.getBrand().getName(), model.getBrand().getSlug(), model.getName(),
                var.getName(), model.getBodyType(), v.getManufactureYear(), v.getKmDriven(), var.getFuelType(), var.getTransmission(),
                v.getOwnersCount(), l.getCity(), l.getLocality(), l.getAskingPrice(), l.getPublishedAt(), l.isFeatured(), l.isDemo(),
                cover == null ? null : image(cover), sellerCard(seller), new TrustSummary(verified, provided));
    }

    /** Public URL for objects uploaded to our own bucket. External (attributed) images keep their own URL. */
    public String publicUrl(String storageKey) {
        return storage.publicUrl(storageKey);
    }

    public static <T> Collection<T> nonNull(Collection<T> c) {
        return c == null ? List.of() : c;
    }
}
