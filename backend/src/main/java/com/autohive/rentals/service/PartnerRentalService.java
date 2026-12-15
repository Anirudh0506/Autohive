package com.autohive.rentals.service;

import com.autohive.bookings.domain.BookingStatus;
import com.autohive.bookings.repo.RentalBookingRepository;
import com.autohive.common.api.ApiError.FieldIssue;
import com.autohive.common.audit.AuditService;
import com.autohive.notifications.service.NotificationService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.security.CurrentUser;
import com.autohive.common.storage.ImageSniffer;
import com.autohive.common.storage.StorageService;
import com.autohive.common.storage.StorageService.Bucket;
import com.autohive.listings.dto.SellDtos.ConfirmImage;
import com.autohive.listings.dto.SellDtos.UploadFile;
import com.autohive.listings.dto.SellDtos.UploadSlot;
import com.autohive.listings.service.ListingMapper;
import com.autohive.rentals.domain.RentalListing;
import com.autohive.rentals.domain.RentalLocation;
import com.autohive.rentals.domain.RentalStatus;
import com.autohive.rentals.dto.RentalDtos.BlackoutDto;
import com.autohive.rentals.dto.RentalDtos.BlackoutRequest;
import com.autohive.rentals.dto.RentalDtos.DocConfirmRequest;
import com.autohive.rentals.dto.RentalDtos.DocSlot;
import com.autohive.rentals.dto.RentalDtos.DocUploadRequest;
import com.autohive.rentals.dto.RentalDtos.DocumentDto;
import com.autohive.rentals.dto.RentalDtos.PartnerDashboard;
import com.autohive.rentals.dto.RentalDtos.PartnerRentalDto;
import com.autohive.rentals.dto.RentalDtos.RentalRequest;
import com.autohive.rentals.dto.RentalDtos.RentalSummary;
import com.autohive.rentals.repo.AvailabilityStore;
import com.autohive.rentals.repo.RentalListingRepository;
import com.autohive.rentals.repo.RentalLocationRepository;
import com.autohive.vehicles.domain.ImageKind;
import com.autohive.vehicles.domain.Vehicle;
import com.autohive.vehicles.domain.VehicleDocument;
import com.autohive.vehicles.domain.VehicleImage;
import com.autohive.vehicles.domain.VehicleVariant;
import com.autohive.vehicles.repo.VehicleDocumentRepository;
import com.autohive.vehicles.repo.VehicleImageRepository;
import com.autohive.vehicles.repo.VehicleRepository;
import com.autohive.vehicles.repo.VehicleVariantRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Rental partner tools: manage rental listings, photos, ownership documents, blackout dates, and the verification hand-off to admins. */
@Service
public class PartnerRentalService {

    static final int MAX_IMAGES = 12;
    private static final Pattern RTO = Pattern.compile("^([A-Z]{2})(\\d{1,2})");

    private final RentalListingRepository rentals;
    private final RentalLocationRepository locations;
    private final VehicleRepository vehicles;
    private final VehicleVariantRepository variants;
    private final VehicleImageRepository images;
    private final VehicleDocumentRepository documents;
    private final AvailabilityStore availability;
    private final RentalBookingRepository bookings;
    private final RentalQueryService queries;
    private final ListingMapper mapper;
    private final StorageService storage;
    private final AuditService audit;
    private final NotificationService notifications;
    private final Clock clock;

    public PartnerRentalService(RentalListingRepository rentals, RentalLocationRepository locations, VehicleRepository vehicles, VehicleVariantRepository variants,
                                VehicleImageRepository images, VehicleDocumentRepository documents, AvailabilityStore availability, RentalBookingRepository bookings,
                                RentalQueryService queries, ListingMapper mapper, StorageService storage, AuditService audit, NotificationService notifications, Clock clock) {
        this.rentals = rentals;
        this.locations = locations;
        this.vehicles = vehicles;
        this.variants = variants;
        this.images = images;
        this.documents = documents;
        this.availability = availability;
        this.bookings = bookings;
        this.queries = queries;
        this.mapper = mapper;
        this.storage = storage;
        this.audit = audit;
        this.notifications = notifications;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ CRUD

    @Transactional
    public PartnerRentalDto create(UUID partnerId, RentalRequest r) {
        VehicleVariant variant = variants.findById(r.variantId()).orElseThrow(() -> AppException.fieldError("variantId", "Unknown vehicle variant"));
        validate(r);
        String reg = r.registrationNumber().replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (vehicles.existsByRegistrationNumber(reg)) {
            throw AppException.conflict("A vehicle with this registration number is already listed");
        }
        Vehicle v = new Vehicle();
        v.setOwnerId(partnerId);
        applyVehicle(v, variant, r, reg);
        vehicles.save(v);
        RentalListing l = new RentalListing();
        l.setVehicle(v);
        l.setPartnerId(partnerId);
        l.setStatus(RentalStatus.DRAFT);
        applyListing(l, variant, r);
        rentals.save(l);
        saveLocations(l, r);
        audit.recordAs(partnerId, "RENTAL_CREATED", "RentalListing", l.getId(), Map.of("title", l.getTitle()));
        return view(l);
    }

    @Transactional
    public PartnerRentalDto update(UUID partnerId, UUID id, RentalRequest r) {
        RentalListing l = owned(partnerId, id);
        if (!l.getStatus().editable()) {
            throw new AppException(ErrorCode.INVALID_STATE, "This listing is being reviewed and cannot be edited right now");
        }
        VehicleVariant variant = variants.findById(r.variantId()).orElseThrow(() -> AppException.fieldError("variantId", "Unknown vehicle variant"));
        validate(r);
        String reg = r.registrationNumber().replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (vehicles.existsByRegistrationNumberAndIdNot(reg, l.getVehicle().getId())) {
            throw AppException.conflict("A vehicle with this registration number is already listed");
        }
        boolean identityChanged = !l.getVehicle().getVariant().getId().equals(variant.getId()) || !reg.equals(l.getVehicle().getRegistrationNumber());
        applyVehicle(l.getVehicle(), variant, r, reg);
        applyListing(l, variant, r);
        locations.deleteByRentalListingId(l.getId());
        locations.flush();
        saveLocations(l, r);
        if (l.getStatus() == RentalStatus.ACTIVE && identityChanged) {
            l.setStatus(RentalStatus.PENDING_VERIFICATION);
        }
        return view(l);
    }

    @Transactional(readOnly = true)
    public PartnerRentalDto get(UUID partnerId, UUID id) {
        return view(owned(partnerId, id));
    }

    @Transactional(readOnly = true)
    public List<PartnerRentalDto> list(UUID partnerId) {
        return rentals.findByPartner(partnerId, PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "createdAt"))).map(this::view).getContent();
    }

    // ------------------------------------------------------------------ lifecycle

    /** Sends the listing for admin verification. Needs photos, an RC document and at least one pickup point. */
    @Transactional
    public PartnerRentalDto submit(UUID partnerId, UUID id) {
        RentalListing l = owned(partnerId, id);
        if (l.getStatus() != RentalStatus.DRAFT && l.getStatus() != RentalStatus.REJECTED) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only drafts and rejected listings can be submitted");
        }
        UUID vehicleId = l.getVehicle().getId();
        List<FieldIssue> problems = new ArrayList<>();
        if (images.countByVehicleId(vehicleId) < 3) {
            problems.add(new FieldIssue("images", "Add at least 3 photos"));
        }
        if (!documents.existsByVehicleIdAndType(vehicleId, VehicleDocument.Type.RC)) {
            problems.add(new FieldIssue("documents", "Upload the vehicle's registration certificate (RC)"));
        }
        if (locations.findByRentalListingIdOrderByName(id).stream().noneMatch(RentalLocation::isPickup)) {
            problems.add(new FieldIssue("locations", "Add at least one pickup location"));
        }
        if (!problems.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "This listing is not ready to submit", problems);
        }
        l.setStatus(RentalStatus.PENDING_VERIFICATION);
        l.setRejectReason(null);
        audit.recordAs(partnerId, "RENTAL_SUBMITTED", "RentalListing", id, null);
        return view(l);
    }

    @Transactional
    public PartnerRentalDto pause(UUID partnerId, UUID id) {
        RentalListing l = owned(partnerId, id);
        if (l.getStatus() != RentalStatus.ACTIVE) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only live listings can be paused");
        }
        l.setStatus(RentalStatus.PAUSED);
        return view(l);
    }

    @Transactional
    public PartnerRentalDto resume(UUID partnerId, UUID id) {
        RentalListing l = owned(partnerId, id);
        if (l.getStatus() != RentalStatus.PAUSED) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only paused listings can be resumed");
        }
        l.setStatus(RentalStatus.ACTIVE);
        return view(l);
    }

    // ------------------------------------------------------------------ photos

    @Transactional(readOnly = true)
    public List<UploadSlot> presignImages(UUID partnerId, UUID id, List<UploadFile> files) {
        RentalListing l = owned(partnerId, id);
        if (images.countByVehicleId(l.getVehicle().getId()) + files.size() > MAX_IMAGES) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "A listing can have at most " + MAX_IMAGES + " photos");
        }
        return files.stream().map(f -> {
            String key = "vehicles/%s/images/%s.%s".formatted(l.getVehicle().getId(), UUID.randomUUID(), ImageSniffer.extensionFor(f.contentType()));
            var up = storage.presignUpload(Bucket.PUBLIC, key, f.contentType(), f.sizeBytes());
            return new UploadSlot(up.url(), up.key(), up.contentType(), up.contentLength(), up.expiresInSeconds());
        }).toList();
    }

    @Transactional
    public PartnerRentalDto confirmImages(UUID partnerId, UUID id, List<ConfirmImage> uploads) {
        RentalListing l = owned(partnerId, id);
        UUID vehicleId = l.getVehicle().getId();
        List<VehicleImage> current = images.findByVehicleIdOrderByPosition(vehicleId);
        if (current.size() + uploads.size() > MAX_IMAGES) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "A listing can have at most " + MAX_IMAGES + " photos");
        }
        Set<String> known = new HashSet<>();
        current.forEach(i -> known.add(i.getStorageKey()));
        int position = current.stream().mapToInt(VehicleImage::getPosition).max().orElse(-1) + 1;
        for (ConfirmImage u : uploads) {
            if (!u.key().startsWith("vehicles/%s/images/".formatted(vehicleId)) || u.key().contains("..")) {
                throw AppException.forbidden("Invalid upload key");
            }
            if (!known.add(u.key())) {
                continue;
            }
            var info = storage.stat(Bucket.PUBLIC, u.key()).orElseThrow(() -> new AppException(ErrorCode.UNPROCESSABLE, "An upload was not found. Please try again."));
            if (info.size() > 8L * 1024 * 1024 || !ImageSniffer.looksLikeImage(storage.readPrefix(Bucket.PUBLIC, u.key(), 12))) {
                storage.delete(Bucket.PUBLIC, u.key());
                throw new AppException(ErrorCode.UNPROCESSABLE, "A file is not a valid JPEG, PNG or WebP image (max 8 MB).");
            }
            VehicleImage img = new VehicleImage();
            img.setVehicleId(vehicleId);
            img.setStorageKey(u.key());
            String url = storage.publicUrl(u.key());
            img.setUrl(url);
            img.setThumbUrl(url);
            img.setKind(u.kind() == null ? ImageKind.EXTERIOR : u.kind());
            img.setPosition(position);
            img.setCover(current.isEmpty() && position == 0);
            images.save(img);
            position++;
        }
        return view(l);
    }

    @Transactional
    public PartnerRentalDto deleteImage(UUID partnerId, UUID id, UUID imageId) {
        RentalListing l = owned(partnerId, id);
        UUID vehicleId = l.getVehicle().getId();
        VehicleImage target = images.findById(imageId).filter(i -> i.getVehicleId().equals(vehicleId)).orElseThrow(() -> AppException.notFound("Photo"));
        images.delete(target);
        images.flush();
        List<VehicleImage> rest = images.findByVehicleIdOrderByPosition(vehicleId);
        for (int i = 0; i < rest.size(); i++) {
            rest.get(i).setPosition(i);
            rest.get(i).setCover(i == 0);
        }
        images.saveAll(rest);
        return view(l);
    }

    // ------------------------------------------------------------------ ownership documents (private bucket)

    @Transactional(readOnly = true)
    public DocSlot presignDocument(UUID partnerId, UUID id, DocUploadRequest r) {
        RentalListing l = owned(partnerId, id);
        String ext = r.contentType().equals("application/pdf") ? "pdf" : ImageSniffer.extensionFor(r.contentType());
        var up = storage.presignUpload(Bucket.PRIVATE, "vehicles/%s/docs/%s/%s.%s".formatted(l.getVehicle().getId(), r.type(), UUID.randomUUID(), ext), r.contentType(), r.sizeBytes());
        return new DocSlot(up.url(), up.key(), up.contentType(), up.contentLength(), up.expiresInSeconds());
    }

    @Transactional
    public PartnerRentalDto confirmDocument(UUID partnerId, UUID id, DocConfirmRequest r) {
        RentalListing l = owned(partnerId, id);
        UUID vehicleId = l.getVehicle().getId();
        if (!r.key().startsWith("vehicles/%s/docs/".formatted(vehicleId)) || r.key().contains("..")) {
            throw AppException.forbidden("Invalid upload key");
        }
        var info = storage.stat(Bucket.PRIVATE, r.key()).orElseThrow(() -> new AppException(ErrorCode.UNPROCESSABLE, "Upload not found. Please try again."));
        byte[] head = storage.readPrefix(Bucket.PRIVATE, r.key(), 12);
        if (info.size() > 10L * 1024 * 1024 || !(ImageSniffer.looksLikeImage(head) || ImageSniffer.looksLikePdf(head))) {
            storage.delete(Bucket.PRIVATE, r.key());
            throw new AppException(ErrorCode.UNPROCESSABLE, "The file must be a JPEG, PNG, WebP or PDF up to 10 MB.");
        }
        VehicleDocument d = new VehicleDocument();
        d.setVehicleId(vehicleId);
        d.setType(VehicleDocument.Type.valueOf(r.type()));
        d.setStorageKey(r.key());
        documents.save(d);
        audit.recordAs(partnerId, "VEHICLE_DOCUMENT_UPLOADED", "VehicleDocument", d.getId(), Map.of("type", r.type()));
        return view(l);
    }

    // ------------------------------------------------------------------ blackout dates

    @Transactional
    public PartnerRentalDto addBlackout(UUID partnerId, UUID id, BlackoutRequest r) {
        RentalListing l = owned(partnerId, id);
        if (!r.to().isAfter(r.from())) {
            throw AppException.fieldError("to", "End must be after start");
        }
        if (availability.blockingBookingOverlaps(l.getId(), r.from(), r.to(), clock.instant(), new UUID(0, 0))) {
            throw AppException.conflict("There is already a booking in this period. Cancel it first if you cannot honour it.");
        }
        try {
            availability.addBlackout(l.getId(), r.from(), r.to(), r.reason() == null ? "BLACKOUT" : r.reason(), r.note());
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw AppException.conflict("These dates overlap another blocked period");
        }
        return view(l);
    }

    @Transactional
    public PartnerRentalDto removeBlackout(UUID partnerId, UUID id, UUID blackoutId) {
        RentalListing l = owned(partnerId, id);
        if (availability.deleteBlackout(l.getId(), blackoutId) == 0) {
            throw AppException.notFound("Blocked period");
        }
        return view(l);
    }

    // ------------------------------------------------------------------ dashboard

    @Transactional(readOnly = true)
    public PartnerDashboard dashboard(UUID partnerId) {
        BigDecimal completedCharge = bookings.sumRentalChargeForPartner(partnerId, BookingStatus.COMPLETED);
        BigDecimal completedFees = bookings.sumPlatformFeeForPartner(partnerId, BookingStatus.COMPLETED);
        BigDecimal upcomingCharge = bookings.sumRentalChargeForPartner(partnerId, BookingStatus.CONFIRMED).add(bookings.sumRentalChargeForPartner(partnerId, BookingStatus.ACTIVE));
        BigDecimal upcomingFees = bookings.sumPlatformFeeForPartner(partnerId, BookingStatus.CONFIRMED).add(bookings.sumPlatformFeeForPartner(partnerId, BookingStatus.ACTIVE));
        // Host earnings = rental charge (after any discount) minus the platform fee. GST and the refundable deposit are not the host's income.
        return new PartnerDashboard(rentals.countByPartnerIdAndStatus(partnerId, RentalStatus.ACTIVE), rentals.countByPartnerIdAndStatus(partnerId, RentalStatus.PENDING_VERIFICATION),
                rentals.countByPartnerIdAndStatus(partnerId, RentalStatus.DRAFT), bookings.countForPartner(partnerId, BookingStatus.PENDING),
                bookings.countForPartner(partnerId, BookingStatus.CONFIRMED), bookings.countForPartner(partnerId, BookingStatus.ACTIVE),
                bookings.countForPartner(partnerId, BookingStatus.COMPLETED), completedCharge.subtract(completedFees).max(BigDecimal.ZERO),
                upcomingCharge.subtract(upcomingFees).max(BigDecimal.ZERO));
    }

    // ------------------------------------------------------------------ admin verification

    @Transactional(readOnly = true)
    public Page<RentalSummary> verificationQueue(RentalStatus status, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), Sort.by(Sort.Direction.ASC, "createdAt"));
        Page<RentalListing> p = rentals.findByStatus(status == null ? RentalStatus.PENDING_VERIFICATION : status, pageable);
        return new PageImpl<>(queries.summaries(p.getContent()), pageable, p.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PartnerRentalDto adminView(UUID id) {
        return view(rentals.findAllWithVehicle(List.of(id)).stream().findFirst().orElseThrow(() -> AppException.notFound("Rental")));
    }

    /** Short-lived signed link to an ownership document. Only admins, and every access is audited. */
    @Transactional
    public String adminDocumentUrl(UUID rentalId, UUID documentId) {
        RentalListing l = rentals.findAllWithVehicle(List.of(rentalId)).stream().findFirst().orElseThrow(() -> AppException.notFound("Rental"));
        VehicleDocument d = documents.findById(documentId).filter(x -> x.getVehicleId().equals(l.getVehicle().getId())).orElseThrow(() -> AppException.notFound("Document"));
        audit.record("VEHICLE_DOCUMENT_VIEWED", "VehicleDocument", documentId, null, Map.of("rental", rentalId.toString()));
        return storage.presignDownload(Bucket.PRIVATE, d.getStorageKey(), Duration.ofMinutes(2));
    }

    @Transactional
    public RentalSummary approve(UUID id) {
        RentalListing l = pendingForAdmin(id);
        if (!documents.existsByVehicleIdAndType(l.getVehicle().getId(), VehicleDocument.Type.RC)) {
            throw new AppException(ErrorCode.INVALID_STATE, "The registration certificate has not been uploaded");
        }
        l.setStatus(RentalStatus.ACTIVE);
        l.setRejectReason(null);
        l.setReviewedBy(CurrentUser.id());
        l.setReviewedAt(clock.instant());
        documents.findByVehicleId(l.getVehicle().getId()).forEach(d -> {
            d.setStatus(VehicleDocument.Status.VERIFIED);
            d.setVerifiedBy(CurrentUser.id());
            d.setVerifiedAt(clock.instant());
        });
        audit.record("RENTAL_APPROVED", "RentalListing", id, Map.of("status", "PENDING_VERIFICATION"), Map.of("status", "ACTIVE"));
        notifications.notify(l.getPartnerId(), "RENTAL_APPROVED", "Your car is live", l.getTitle() + " passed verification and can now be booked.", "/partner/rentals/" + id);
        return queries.summaries(List.of(l)).get(0);
    }

    @Transactional
    public RentalSummary reject(UUID id, String reason) {
        RentalListing l = pendingForAdmin(id);
        l.setStatus(RentalStatus.REJECTED);
        l.setRejectReason(reason.trim());
        l.setReviewedBy(CurrentUser.id());
        l.setReviewedAt(clock.instant());
        audit.record("RENTAL_REJECTED", "RentalListing", id, Map.of("status", "PENDING_VERIFICATION"), Map.of("status", "REJECTED", "reason", reason.trim()));
        notifications.notify(l.getPartnerId(), "RENTAL_REJECTED", "Your listing needs changes", reason.trim(), "/partner/rentals/" + id);
        return queries.summaries(List.of(l)).get(0);
    }

    private RentalListing pendingForAdmin(UUID id) {
        RentalListing l = rentals.findAllWithVehicle(List.of(id)).stream().findFirst().orElseThrow(() -> AppException.notFound("Rental"));
        if (l.getStatus() != RentalStatus.PENDING_VERIFICATION) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only listings awaiting verification can be reviewed");
        }
        return l;
    }

    // ------------------------------------------------------------------ helpers

    RentalListing owned(UUID partnerId, UUID id) {
        return rentals.findAllWithVehicle(List.of(id)).stream().findFirst().filter(r -> r.getPartnerId().equals(partnerId)).orElseThrow(() -> AppException.notFound("Rental"));
    }

    private void validate(RentalRequest r) {
        int now = Year.now(clock).getValue();
        if (r.manufactureYear() > now) {
            throw AppException.fieldError("manufactureYear", "Manufacturing year cannot be in the future");
        }
        if (r.hourlyPrice() != null && r.hourlyPrice().compareTo(r.dailyPrice()) >= 0) {
            throw AppException.fieldError("hourlyPrice", "The hourly price should be lower than the daily price");
        }
        if (r.locations().stream().noneMatch(l -> l.pickup())) {
            throw AppException.fieldError("locations", "Add at least one pickup location");
        }
        if (r.locations().stream().noneMatch(l -> l.dropoff())) {
            throw AppException.fieldError("locations", "Add at least one drop-off location");
        }
    }

    private void applyVehicle(Vehicle v, VehicleVariant variant, RentalRequest r, String reg) {
        v.setVariant(variant);
        v.setRegistrationNumber(reg);
        Matcher m = RTO.matcher(reg);
        if (m.find()) {
            v.setRegistrationRto(m.group(1) + (m.group(2).length() == 1 ? "0" + m.group(2) : m.group(2)));
        }
        v.setManufactureYear(r.manufactureYear());
        v.setRegistrationYear(r.manufactureYear());
        v.setKmDriven(r.kmDriven());
        v.setOwnersCount(1);
        v.setColour(r.colour() == null || r.colour().isBlank() ? null : r.colour().trim());
    }

    private void applyListing(RentalListing l, VehicleVariant variant, RentalRequest r) {
        var model = variant.getModel();
        l.setTitle("%s %s %s".formatted(model.getBrand().getName(), model.getName(), variant.getName()));
        l.setCity(r.city().trim());
        l.setDescription(r.description());
        l.setDailyPrice(r.dailyPrice());
        l.setHourlyPrice(r.hourlyPrice());
        l.setWeeklyDiscountPct(r.weeklyDiscountPct() == null ? BigDecimal.ZERO : r.weeklyDiscountPct());
        l.setSecurityDeposit(r.securityDeposit());
        l.setKmAllowancePerDay(r.kmAllowancePerDay());
        l.setExcessKmRate(r.excessKmRate());
        l.setFuelPolicy(r.fuelPolicy() == null || r.fuelPolicy().isBlank() ? "Return with the same fuel level as at pickup" : r.fuelPolicy().trim());
        l.setMinDurationHours(r.minDurationHours());
        l.setMaxDurationDays(r.maxDurationDays());
        l.setMinNoticeHours(r.minNoticeHours());
        l.setBookingMode(r.bookingMode());
        l.setInsuranceInfo(r.insuranceInfo());
        l.setPickupInstructions(r.pickupInstructions());
    }

    private void saveLocations(RentalListing l, RentalRequest r) {
        r.locations().forEach(x -> {
            RentalLocation loc = new RentalLocation();
            loc.setRentalListingId(l.getId());
            loc.setName(x.name().trim());
            loc.setAddress(x.address().trim());
            loc.setCity(l.getCity());
            loc.setPickup(x.pickup());
            loc.setDropoff(x.dropoff());
            locations.save(loc);
        });
    }

    private PartnerRentalDto view(RentalListing l) {
        Vehicle v = l.getVehicle();
        RentalSummary summary = queries.summaries(List.of(l)).get(0);
        var model = v.getVariant().getModel();
        List<DocumentDto> docs = documents.findByVehicleId(v.getId()).stream().map(d -> new DocumentDto(d.getId(), d.getType().name(), d.getStatus().name(), d.getRejectReason())).toList();
        List<BlackoutDto> blackouts = availability.blackouts(l.getId()).stream().map(b -> new BlackoutDto(b.id(), b.from(), b.to(), b.reason(), b.note())).toList();
        return new PartnerRentalDto(summary, l.getStatus(), l.getRejectReason(), v.getRegistrationNumber(), v.getVariant().getId(), model.getSlug(), v.getManufactureYear(), v.getKmDriven(),
                v.getColour(), l.getWeeklyDiscountPct(), l.getFuelPolicy(), l.getMinDurationHours(), l.getMaxDurationDays(), l.getMinNoticeHours(), l.getExcessKmRate(), l.getInsuranceInfo(),
                l.getPickupInstructions(), l.getDescription(), queries.locationDtos(l.getId()), images.findByVehicleIdOrderByPosition(v.getId()).stream().map(mapper::image).toList(), docs, blackouts,
                l.isDemo());
    }
}
