package com.autohive.listings.service;

import com.autohive.common.audit.AuditService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.storage.ImageSniffer;
import com.autohive.common.storage.StorageService;
import com.autohive.common.storage.StorageService.Bucket;
import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.domain.SaleListing;
import com.autohive.listings.dto.ListingDtos.ImageDto;
import com.autohive.listings.dto.SellDtos.ConfirmImage;
import com.autohive.listings.dto.SellDtos.ListingRequest;
import com.autohive.listings.dto.SellDtos.ListingStats;
import com.autohive.listings.dto.SellDtos.SellerDashboard;
import com.autohive.listings.dto.SellDtos.SellerListingDto;
import com.autohive.listings.dto.SellDtos.UploadFile;
import com.autohive.listings.dto.SellDtos.UploadSlot;
import com.autohive.listings.repo.FavouriteRepository;
import com.autohive.listings.repo.SaleListingRepository;
import com.autohive.listings.repo.SellerEnquiryRepository;
import com.autohive.listings.repo.TestDriveRepository;
import com.autohive.vehicles.domain.FactKey;
import com.autohive.vehicles.domain.ImageKind;
import com.autohive.vehicles.domain.Provenance;
import com.autohive.vehicles.domain.Vehicle;
import com.autohive.vehicles.domain.VehicleImage;
import com.autohive.vehicles.domain.VehicleTrustFact;
import com.autohive.vehicles.domain.VehicleVariant;
import com.autohive.vehicles.repo.VehicleImageRepository;
import com.autohive.vehicles.repo.VehicleRepository;
import com.autohive.vehicles.repo.VehicleTrustFactRepository;
import com.autohive.vehicles.repo.VehicleVariantRepository;
import java.time.Clock;
import java.time.Year;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seller-side listing management: create and edit a draft, upload photos, submit for review, and the
 * pause / resume / sold / remove transitions. Every method checks that the caller owns the listing.
 */
@Service
public class SellerListingService {

    static final int MAX_IMAGES = 12;
    static final int MIN_IMAGES_TO_SUBMIT = 3;
    private static final Pattern RTO = Pattern.compile("^([A-Z]{2})(\\d{1,2})");
    private static final Set<FactKey> SELLER_FACTS = EnumSet.of(FactKey.ACCIDENT_DISCLOSURE, FactKey.INSURANCE, FactKey.PUC, FactKey.SERVICE_HISTORY);

    private final SaleListingRepository listings;
    private final VehicleRepository vehicles;
    private final VehicleVariantRepository variants;
    private final VehicleImageRepository images;
    private final VehicleTrustFactRepository facts;
    private final ListingMapper mapper;
    private final StorageService storage;
    private final AuditService audit;
    private final FavouriteRepository favourites;
    private final SellerEnquiryRepository enquiries;
    private final TestDriveRepository drives;
    private final Clock clock;

    public SellerListingService(SaleListingRepository listings, VehicleRepository vehicles, VehicleVariantRepository variants,
                                VehicleImageRepository images, VehicleTrustFactRepository facts, ListingMapper mapper, StorageService storage,
                                AuditService audit, FavouriteRepository favourites, SellerEnquiryRepository enquiries, TestDriveRepository drives,
                                Clock clock) {
        this.listings = listings;
        this.vehicles = vehicles;
        this.variants = variants;
        this.images = images;
        this.facts = facts;
        this.mapper = mapper;
        this.storage = storage;
        this.audit = audit;
        this.favourites = favourites;
        this.enquiries = enquiries;
        this.drives = drives;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ create / edit / read

    @Transactional
    public SellerListingDto create(UUID sellerId, ListingRequest r) {
        VehicleVariant variant = variants.findById(r.variantId()).orElseThrow(() -> AppException.fieldError("variantId", "Unknown vehicle variant"));
        validateYears(r);
        String reg = normalizeRegistration(r.registrationNumber());
        if (vehicles.existsByRegistrationNumber(reg)) {
            throw AppException.conflict("A listing for this registration number already exists");
        }
        Vehicle v = new Vehicle();
        v.setOwnerId(sellerId);
        applyVehicle(v, variant, r, reg);
        vehicles.save(v);

        SaleListing l = new SaleListing();
        l.setVehicle(v);
        l.setSellerId(sellerId);
        applyListing(l, variant, r);
        l.setStatus(ListingStatus.DRAFT);
        listings.save(l);
        saveFacts(v, r);
        audit.recordAs(sellerId, "LISTING_CREATED", "SaleListing", l.getId(), Map.of("title", l.getTitle()));
        return view(l);
    }

    @Transactional
    public SellerListingDto update(UUID sellerId, UUID listingId, ListingRequest r) {
        SaleListing l = loadOwned(sellerId, listingId);
        if (!l.getStatus().editable()) {
            throw new AppException(ErrorCode.INVALID_STATE, "A listing in status " + l.getStatus() + " cannot be edited");
        }
        VehicleVariant variant = variants.findById(r.variantId()).orElseThrow(() -> AppException.fieldError("variantId", "Unknown vehicle variant"));
        validateYears(r);
        Vehicle v = l.getVehicle();
        String reg = normalizeRegistration(r.registrationNumber());
        if (vehicles.existsByRegistrationNumberAndIdNot(reg, v.getId())) {
            throw AppException.conflict("A listing for this registration number already exists");
        }
        boolean identityChanged = !v.getVariant().getId().equals(variant.getId()) || v.getManufactureYear() != r.manufactureYear()
                || v.getRegistrationYear() != r.registrationYear() || v.getKmDriven() != r.kmDriven() || v.getOwnersCount() != r.ownersCount()
                || !reg.equals(v.getRegistrationNumber());
        applyVehicle(v, variant, r, reg);
        applyListing(l, variant, r);
        facts.deleteSellerProvided(v.getId());
        facts.flush();
        saveFacts(v, r);
        if (l.getStatus() == ListingStatus.ACTIVE && identityChanged) {
            // Changing what the car is must be reviewed again before buyers see it.
            l.setStatus(ListingStatus.PENDING_REVIEW);
            audit.recordAs(sellerId, "LISTING_SENT_FOR_REREVIEW", "SaleListing", listingId, null);
        }
        return view(l);
    }

    @Transactional(readOnly = true)
    public SellerListingDto get(UUID sellerId, UUID listingId) {
        return view(loadOwned(sellerId, listingId));
    }

    @Transactional(readOnly = true)
    public Page<SellerListingDto> list(UUID sellerId, ListingStatus status, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SaleListing> p = listings.findBySeller(sellerId, status, pageable);
        return p.map(this::view);
    }

    @Transactional(readOnly = true)
    public SellerDashboard dashboard(UUID sellerId) {
        return new SellerDashboard(
                listings.countBySellerIdAndStatus(sellerId, ListingStatus.ACTIVE), listings.countBySellerIdAndStatus(sellerId, ListingStatus.PENDING_REVIEW),
                listings.countBySellerIdAndStatus(sellerId, ListingStatus.DRAFT), listings.countBySellerIdAndStatus(sellerId, ListingStatus.PAUSED),
                listings.countBySellerIdAndStatus(sellerId, ListingStatus.REJECTED), listings.countBySellerIdAndStatus(sellerId, ListingStatus.SOLD),
                listings.totalViews(sellerId), favourites.countReceivedBySeller(sellerId), enquiries.countNewForSeller(sellerId),
                drives.countPendingForSeller(sellerId));
    }

    // ------------------------------------------------------------------ lifecycle

    @Transactional
    public SellerListingDto submit(UUID sellerId, UUID listingId) {
        SaleListing l = loadOwned(sellerId, listingId);
        if (l.getStatus() != ListingStatus.DRAFT && l.getStatus() != ListingStatus.REJECTED) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only drafts and rejected listings can be submitted");
        }
        List<VehicleImage> imgs = images.findByVehicleIdOrderByPosition(l.getVehicle().getId());
        List<com.autohive.common.api.ApiError.FieldIssue> problems = new ArrayList<>();
        if (imgs.size() < MIN_IMAGES_TO_SUBMIT) {
            problems.add(new com.autohive.common.api.ApiError.FieldIssue("images", "Add at least " + MIN_IMAGES_TO_SUBMIT + " photos"));
        }
        if (imgs.stream().noneMatch(i -> i.getKind() == ImageKind.EXTERIOR)) {
            problems.add(new com.autohive.common.api.ApiError.FieldIssue("images", "Add at least one exterior photo"));
        }
        if (!problems.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "This listing is not ready to submit", problems);
        }
        l.setStatus(ListingStatus.PENDING_REVIEW);
        l.setRejectReason(null);
        audit.recordAs(sellerId, "LISTING_SUBMITTED", "SaleListing", listingId, null);
        return view(l);
    }

    @Transactional
    public SellerListingDto pause(UUID sellerId, UUID id) {
        return move(sellerId, id, ListingStatus.PAUSED, "LISTING_PAUSED");
    }

    @Transactional
    public SellerListingDto resume(UUID sellerId, UUID id) {
        SaleListing l = loadOwned(sellerId, id);
        if (l.getStatus() != ListingStatus.PAUSED) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only paused listings can be resumed");
        }
        return move(sellerId, id, ListingStatus.ACTIVE, "LISTING_RESUMED");
    }

    @Transactional
    public SellerListingDto markSold(UUID sellerId, UUID id) {
        return move(sellerId, id, ListingStatus.SOLD, "LISTING_SOLD");
    }

    @Transactional
    public SellerListingDto deactivate(UUID sellerId, UUID id) {
        return move(sellerId, id, ListingStatus.REMOVED, "LISTING_REMOVED");
    }

    private SellerListingDto move(UUID sellerId, UUID id, ListingStatus next, String auditAction) {
        SaleListing l = loadOwned(sellerId, id);
        if (!l.getStatus().canMoveTo(next)) {
            throw new AppException(ErrorCode.INVALID_STATE, "A listing in status " + l.getStatus() + " cannot move to " + next);
        }
        l.setStatus(next);
        audit.recordAs(sellerId, auditAction, "SaleListing", id, null);
        return view(l);
    }

    // ------------------------------------------------------------------ photos

    @Transactional(readOnly = true)
    public List<UploadSlot> presignUploads(UUID sellerId, UUID listingId, List<UploadFile> files) {
        SaleListing l = loadOwned(sellerId, listingId);
        requireEditable(l);
        long existing = images.countByVehicleId(l.getVehicle().getId());
        if (existing + files.size() > MAX_IMAGES) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "A listing can have at most " + MAX_IMAGES + " photos");
        }
        List<UploadSlot> out = new ArrayList<>();
        for (UploadFile f : files) {
            String key = "vehicles/%s/images/%s.%s".formatted(l.getVehicle().getId(), UUID.randomUUID(), ImageSniffer.extensionFor(f.contentType()));
            var up = storage.presignUpload(Bucket.PUBLIC, key, f.contentType(), f.sizeBytes());
            out.add(new UploadSlot(up.url(), up.key(), up.contentType(), up.contentLength(), up.expiresInSeconds()));
        }
        return out;
    }

    @Transactional
    public SellerListingDto confirmImages(UUID sellerId, UUID listingId, List<ConfirmImage> uploads) {
        SaleListing l = loadOwned(sellerId, listingId);
        requireEditable(l);
        UUID vehicleId = l.getVehicle().getId();
        List<VehicleImage> current = images.findByVehicleIdOrderByPosition(vehicleId);
        if (current.size() + uploads.size() > MAX_IMAGES) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "A listing can have at most " + MAX_IMAGES + " photos");
        }
        Set<String> known = new HashSet<>();
        current.forEach(i -> known.add(i.getStorageKey()));
        int position = current.stream().mapToInt(VehicleImage::getPosition).max().orElse(-1) + 1;
        for (ConfirmImage u : uploads) {
            String key = u.key();
            if (!key.startsWith("vehicles/%s/images/".formatted(vehicleId)) || key.contains("..")) {
                throw AppException.forbidden("Invalid upload key");
            }
            if (!known.add(key)) {
                continue; // already attached, confirm is idempotent
            }
            var info = storage.stat(Bucket.PUBLIC, key).orElseThrow(() -> new AppException(ErrorCode.UNPROCESSABLE, "An upload was not found. Please try again."));
            if (info.size() > 8L * 1024 * 1024 || !ImageSniffer.looksLikeImage(storage.readPrefix(Bucket.PUBLIC, key, 12))) {
                storage.delete(Bucket.PUBLIC, key);
                throw new AppException(ErrorCode.UNPROCESSABLE, "A file is not a valid JPEG, PNG or WebP image (max 8 MB).");
            }
            VehicleImage img = new VehicleImage();
            img.setVehicleId(vehicleId);
            img.setStorageKey(key);
            String url = storage.publicUrl(key);
            img.setUrl(url);
            img.setThumbUrl(url);
            img.setKind(u.kind() == null ? ImageKind.EXTERIOR : u.kind());
            img.setPosition(position++);
            img.setCover(current.isEmpty() && img.getPosition() == 0);
            images.save(img);
        }
        sendBackToReviewIfActive(l, sellerId);
        return view(l);
    }

    @Transactional
    public SellerListingDto deleteImage(UUID sellerId, UUID listingId, UUID imageId) {
        SaleListing l = loadOwned(sellerId, listingId);
        requireEditable(l);
        UUID vehicleId = l.getVehicle().getId();
        VehicleImage target = images.findById(imageId).filter(i -> i.getVehicleId().equals(vehicleId))
                .orElseThrow(() -> AppException.notFound("Photo"));
        images.delete(target);
        images.flush();
        if (target.getStorageKey() != null) {
            try {
                storage.delete(Bucket.PUBLIC, target.getStorageKey());
            } catch (RuntimeException ignored) {
                // object cleanup is best effort
            }
        }
        repack(images.findByVehicleIdOrderByPosition(vehicleId));
        sendBackToReviewIfActive(l, sellerId);
        return view(l);
    }

    @Transactional
    public SellerListingDto reorderImages(UUID sellerId, UUID listingId, List<UUID> orderedIds) {
        SaleListing l = loadOwned(sellerId, listingId);
        requireEditable(l);
        List<VehicleImage> current = images.findByVehicleIdOrderByPosition(l.getVehicle().getId());
        if (orderedIds.size() != current.size() || !new HashSet<>(orderedIds).equals(new HashSet<>(current.stream().map(VehicleImage::getId).toList()))) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Send every photo id exactly once");
        }
        Map<UUID, VehicleImage> byId = new java.util.HashMap<>();
        current.forEach(i -> byId.put(i.getId(), i));
        List<VehicleImage> ordered = orderedIds.stream().map(byId::get).toList();
        repack(ordered);
        return view(l);
    }

    private void repack(List<VehicleImage> ordered) {
        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).setPosition(i);
            ordered.get(i).setCover(i == 0);
        }
        images.saveAll(ordered);
    }

    private void sendBackToReviewIfActive(SaleListing l, UUID sellerId) {
        if (l.getStatus() == ListingStatus.ACTIVE) {
            l.setStatus(ListingStatus.PENDING_REVIEW);
            audit.recordAs(sellerId, "LISTING_SENT_FOR_REREVIEW", "SaleListing", l.getId(), Map.of("reason", "photos changed"));
        }
    }

    private static void requireEditable(SaleListing l) {
        if (!l.getStatus().editable()) {
            throw new AppException(ErrorCode.INVALID_STATE, "A listing in status " + l.getStatus() + " cannot be edited");
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Ownership check. Returns 404 (not 403) for other people's listings so ids cannot be probed. */
    SaleListing loadOwned(UUID sellerId, UUID listingId) {
        return listings.findAllWithVehicle(List.of(listingId)).stream().findFirst()
                .filter(l -> l.getSellerId().equals(sellerId)).orElseThrow(() -> AppException.notFound("Listing"));
    }

    private SellerListingDto view(SaleListing l) {
        Vehicle v = l.getVehicle();
        List<VehicleImage> imgs = images.findByVehicleIdOrderByPosition(v.getId());
        var summary = mapper.toSummary(l);
        List<ImageDto> imageDtos = imgs.stream().map(mapper::image).toList();
        var trust = mapper.trustProfile(facts.findByVehicle(v.getId()));
        ListingStats stats = new ListingStats(l.getViewCount(), favourites.countForListing(l.getId()), enquiries.countByListingId(l.getId()),
                drives.countByListingId(l.getId()));
        var model = v.getVariant().getModel();
        return new SellerListingDto(summary, l.getStatus(), l.getRejectReason(), v.getRegistrationNumber(), v.getVariant().getId(), model.getSlug(),
                v.getRegistrationYear(), v.getColour(), l.getDescription(), v.getConditionNotes(), imageDtos, trust, stats, l.getCreatedAt(), l.isDemo());
    }

    private void validateYears(ListingRequest r) {
        int now = Year.now(clock).getValue();
        if (r.manufactureYear() > now) {
            throw AppException.fieldError("manufactureYear", "Manufacturing year cannot be in the future");
        }
        if (r.registrationYear() < r.manufactureYear() || r.registrationYear() > now) {
            throw AppException.fieldError("registrationYear", "Registration year must be between the manufacturing year and this year");
        }
    }

    static String normalizeRegistration(String raw) {
        return raw.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    private void applyVehicle(Vehicle v, VehicleVariant variant, ListingRequest r, String reg) {
        v.setVariant(variant);
        v.setRegistrationNumber(reg);
        Matcher m = RTO.matcher(reg);
        if (m.find()) {
            v.setRegistrationRto(m.group(1) + (m.group(2).length() == 1 ? "0" + m.group(2) : m.group(2)));
        }
        v.setManufactureYear(r.manufactureYear());
        v.setRegistrationYear(r.registrationYear());
        v.setKmDriven(r.kmDriven());
        v.setOwnersCount(r.ownersCount());
        v.setColour(blank(r.colour()));
        v.setConditionNotes(blank(r.conditionNotes()));
    }

    private void applyListing(SaleListing l, VehicleVariant variant, ListingRequest r) {
        var model = variant.getModel();
        l.setTitle("%d %s %s %s".formatted(r.manufactureYear(), model.getBrand().getName(), model.getName(), variant.getName()));
        l.setDescription(blank(r.description()));
        l.setAskingPrice(r.askingPrice());
        l.setCity(r.city().trim());
        l.setLocality(blank(r.locality()));
    }

    private void saveFacts(Vehicle v, ListingRequest r) {
        String rto = v.getRegistrationRto() == null ? "" : " under RTO " + v.getRegistrationRto();
        facts.save(new VehicleTrustFact(v.getId(), FactKey.REGISTRATION, Provenance.SELLER_PROVIDED, "Registered" + rto + " (" + r.registrationYear() + ")"));
        facts.save(new VehicleTrustFact(v.getId(), FactKey.OWNER_COUNT, Provenance.SELLER_PROVIDED, r.ownersCount() + " previous owner(s), as stated by the seller"));
        if (r.facts() != null) {
            for (var e : r.facts().entrySet()) {
                FactKey key;
                try {
                    key = FactKey.valueOf(e.getKey());
                } catch (IllegalArgumentException ex) {
                    throw AppException.fieldError("facts", "Unknown item: " + e.getKey());
                }
                if (!SELLER_FACTS.contains(key)) {
                    throw AppException.fieldError("facts", key + " cannot be set by the seller");
                }
                if (e.getValue() != null && !e.getValue().isBlank()) {
                    facts.save(new VehicleTrustFact(v.getId(), key, Provenance.SELLER_PROVIDED, e.getValue().trim()));
                }
            }
        }
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
