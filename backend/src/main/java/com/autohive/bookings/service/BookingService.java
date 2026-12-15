package com.autohive.bookings.service;

import com.autohive.bookings.domain.BookingStatus;
import com.autohive.bookings.domain.RentalBooking;
import com.autohive.bookings.dto.BookingDtos.BookingDto;
import com.autohive.bookings.dto.BookingDtos.CancellationPreview;
import com.autohive.bookings.dto.BookingDtos.CreateBookingRequest;
import com.autohive.bookings.dto.BookingDtos.DriverRequest;
import com.autohive.bookings.dto.BookingDtos.LicenceView;
import com.autohive.bookings.dto.BookingDtos.Receipt;
import com.autohive.bookings.dto.BookingDtos.RentalRef;
import com.autohive.bookings.dto.BookingDtos.RenterInfo;
import com.autohive.bookings.repo.RentalBookingRepository;
import com.autohive.common.audit.AuditService;
import com.autohive.notifications.service.NotificationService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.security.FieldEncryptor;
import com.autohive.common.storage.ImageSniffer;
import com.autohive.common.storage.StorageService;
import com.autohive.common.storage.StorageService.Bucket;
import com.autohive.config.BusinessRulesProperties;
import com.autohive.listings.service.ListingMapper;
import com.autohive.payments.domain.Payment;
import com.autohive.payments.domain.Refund;
import com.autohive.payments.service.PaymentService;
import com.autohive.rentals.domain.BookingMode;
import com.autohive.rentals.domain.RentalListing;
import com.autohive.rentals.domain.RentalLocation;
import com.autohive.rentals.domain.RentalStatus;
import com.autohive.rentals.dto.RentalDtos.QuoteDto;
import com.autohive.rentals.repo.AvailabilityStore;
import com.autohive.rentals.repo.RentalListingRepository;
import com.autohive.rentals.repo.RentalLocationRepository;
import com.autohive.rentals.service.RentalPricing;
import com.autohive.rentals.service.RentalQueryService;
import com.autohive.users.domain.User;
import com.autohive.users.repo.UserRepository;
import com.autohive.vehicles.domain.VehicleImage;
import com.autohive.vehicles.repo.VehicleImageRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rental bookings. Every write that can reserve or release a vehicle first takes a row lock on the rental listing, so bookings for the same car
 * are processed one at a time. The database exclusion constraint on (listing, period) is the final guarantee against double booking.
 */
@Service
public class BookingService {

    private static final Set<BookingStatus> OPEN = EnumSet.of(BookingStatus.PENDING, BookingStatus.PAYMENT_PENDING);
    private static final String REF_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RentalBookingRepository bookings;
    private final RentalListingRepository rentals;
    private final RentalLocationRepository locations;
    private final AvailabilityStore availability;
    private final RentalPricing pricing;
    private final PaymentService payments;
    private final UserRepository users;
    private final VehicleImageRepository images;
    private final ListingMapper listingMapper;
    private final RentalQueryService rentalQueries;
    private final BusinessRulesProperties rules;
    private final StorageService storage;
    private final FieldEncryptor encryptor;
    private final AuditService audit;
    private final ObjectMapper json;
    private final NotificationService notifications;
    private final Clock clock;

    public BookingService(RentalBookingRepository bookings, RentalListingRepository rentals, RentalLocationRepository locations, AvailabilityStore availability,
                          RentalPricing pricing, PaymentService payments, UserRepository users, VehicleImageRepository images, ListingMapper listingMapper,
                          RentalQueryService rentalQueries, BusinessRulesProperties rules, StorageService storage, FieldEncryptor encryptor, AuditService audit,
                          ObjectMapper json, NotificationService notifications, Clock clock) {
        this.bookings = bookings;
        this.rentals = rentals;
        this.locations = locations;
        this.availability = availability;
        this.pricing = pricing;
        this.payments = payments;
        this.users = users;
        this.images = images;
        this.listingMapper = listingMapper;
        this.rentalQueries = rentalQueries;
        this.rules = rules;
        this.storage = storage;
        this.encryptor = encryptor;
        this.audit = audit;
        this.json = json;
        this.notifications = notifications;
        this.clock = clock;
    }

    private RentalListing listingOf(RentalBooking b) {
        return rentals.findById(b.getRentalListingId()).orElseThrow();
    }

    private void tellRenter(RentalBooking b, String type, String title, String body) {
        notifications.notify(b.getRenterId(), type, title, body, "/account/bookings/" + b.getId());
    }

    private void tellPartner(RentalBooking b, String type, String title, String body) {
        notifications.notify(listingOf(b).getPartnerId(), type, title, body, "/partner");
    }


    // ================================================================== renter

    @Transactional
    public BookingDto create(UUID renterId, CreateBookingRequest req) {
        // 1. Serialise all booking activity for this vehicle.
        RentalListing l = rentals.lockById(req.rentalId()).filter(r -> r.getStatus() == RentalStatus.ACTIVE).orElseThrow(() -> AppException.notFound("Rental"));
        if (l.getPartnerId().equals(renterId)) {
            throw new AppException(ErrorCode.INVALID_STATE, "You cannot rent your own car");
        }
        Instant now = clock.instant();
        pricing.validateWindow(l, req.startAt(), req.endAt(), now);
        RentalLocation pickup = location(l, req.pickupLocationId(), true);
        RentalLocation drop = location(l, req.dropLocationId(), false);

        // Double-click / retry safety: the same renter asking for the same dates gets the booking they already have.
        for (RentalBooking dup : bookings.findOpenDuplicate(renterId, l.getId(), req.startAt(), req.endAt(), OPEN)) {
            if (dup.getStatus() == BookingStatus.PENDING || (dup.getHoldExpiresAt() != null && dup.getHoldExpiresAt().isAfter(now))) {
                return map(dup, renterId, false);
            }
        }
        if (bookings.countByRenterIdAndStatusIn(renterId, OPEN) >= 3) {
            throw new AppException(ErrorCode.INVALID_STATE, "You have several unfinished bookings. Complete or cancel one first.");
        }

        // 2. Release holds that ran out, then check the dates under the lock.
        availability.expireHoldsFor(l.getId(), now);
        if (availability.blackoutOverlaps(l.getId(), req.startAt(), req.endAt())
                || availability.blockingBookingOverlaps(l.getId(), req.startAt(), req.endAt(), now, new UUID(0, 0))) {
            throw unavailable();
        }

        QuoteDto quote = pricing.quote(l, req.startAt(), req.endAt());
        RentalBooking b = new RentalBooking();
        b.setBookingRef("AH" + randomRef());
        b.setRentalListingId(l.getId());
        b.setRenterId(renterId);
        b.setPickupLocationId(pickup.getId());
        b.setDropLocationId(drop.getId());
        b.setStartAt(req.startAt());
        b.setEndAt(req.endAt());
        b.setBaseAmount(quote.rentalCharge());
        b.setPlatformFee(quote.platformFee());
        b.setGstAmount(quote.gstAmount());
        b.setDepositAmount(quote.depositAmount());
        b.setTotalAmount(quote.totalAmount());
        b.setPriceBreakdown(json.convertValue(quote, new TypeReference<Map<String, Object>>() {}));
        if (l.getBookingMode() == BookingMode.INSTANT) {
            b.setStatus(BookingStatus.PAYMENT_PENDING);
            b.setHoldExpiresAt(now.plus(Duration.ofMinutes(rules.rental().bookingHoldMinutes())));
        } else {
            b.setStatus(BookingStatus.PENDING); // does not reserve the car until the host approves
        }
        try {
            bookings.saveAndFlush(b);
        } catch (DataIntegrityViolationException e) {
            throw unavailable(); // exclusion constraint: someone else holds these dates
        }
        audit.recordAs(renterId, "BOOKING_CREATED", "RentalBooking", b.getId(), Map.of("ref", b.getBookingRef(), "status", b.getStatus().name()));
        if (b.getStatus() == BookingStatus.PENDING) {
            tellPartner(b, "BOOKING_REQUESTED", "New booking request", "A renter asked for " + l.getTitle() + ". Approve or decline it from your dashboard.");
        }
        return map(b, renterId, false);
    }

    @Transactional(readOnly = true)
    public List<BookingDto> list(UUID renterId) {
        return bookings.findByRenterIdOrderByStartAtDesc(renterId).stream().map(b -> map(b, renterId, false)).toList();
    }

    @Transactional(readOnly = true)
    public BookingDto get(UUID renterId, UUID id) {
        return map(owned(renterId, id), renterId, false);
    }

    @Transactional
    public BookingDto setDriver(UUID renterId, UUID id, DriverRequest r) {
        RentalBooking b = owned(renterId, id);
        requireOpen(b);
        b.setDriverName(r.driverName().trim());
        b.setDriverPhone(com.autohive.common.util.PhoneNumbers.normalize(r.driverPhone()).orElseThrow(() -> AppException.fieldError("driverPhone", "Invalid mobile number")));
        b.setLicenceNumberEnc(encryptor.encrypt(r.licenceNumber().trim().toUpperCase(Locale.ROOT)));
        audit.recordAs(renterId, "DRIVER_DETAILS_SAVED", "RentalBooking", id, null);
        return map(b, renterId, false);
    }

    @Transactional(readOnly = true)
    public StorageService.PresignedUpload licenceUploadUrl(UUID renterId, UUID id, String contentType, long size) {
        RentalBooking b = owned(renterId, id);
        requireOpen(b);
        String ext = contentType.equals("application/pdf") ? "pdf" : ImageSniffer.extensionFor(contentType);
        return storage.presignUpload(Bucket.PRIVATE, "licences/%s/%s.%s".formatted(id, UUID.randomUUID(), ext), contentType, size);
    }

    @Transactional
    public BookingDto confirmLicenceUpload(UUID renterId, UUID id, String key) {
        RentalBooking b = owned(renterId, id);
        requireOpen(b);
        if (!key.startsWith("licences/%s/".formatted(id)) || key.contains("..")) {
            throw AppException.forbidden("Invalid upload key");
        }
        var info = storage.stat(Bucket.PRIVATE, key).orElseThrow(() -> new AppException(ErrorCode.UNPROCESSABLE, "Upload not found. Please try again."));
        byte[] head = storage.readPrefix(Bucket.PRIVATE, key, 12);
        if (info.size() > 10L * 1024 * 1024 || !(ImageSniffer.looksLikeImage(head) || ImageSniffer.looksLikePdf(head))) {
            storage.delete(Bucket.PRIVATE, key);
            throw new AppException(ErrorCode.UNPROCESSABLE, "The file must be a JPEG, PNG, WebP or PDF up to 10 MB.");
        }
        b.setLicenceDocKey(key);
        audit.recordAs(renterId, "LICENCE_UPLOADED", "RentalBooking", id, null);
        return map(b, renterId, false);
    }

    @Transactional
    public BookingDto acceptTerms(UUID renterId, UUID id) {
        RentalBooking b = owned(renterId, id);
        requireOpen(b);
        b.setTermsAcceptedAt(clock.instant());
        return map(b, renterId, false);
    }

    @Transactional(readOnly = true)
    public CancellationPreview preview(UUID renterId, UUID id) {
        return previewFor(owned(renterId, id));
    }

    @Transactional
    public BookingDto cancel(UUID renterId, UUID id, String reason) {
        RentalBooking b = owned(renterId, id);
        if (b.getStatus() != BookingStatus.PENDING && b.getStatus() != BookingStatus.PAYMENT_PENDING && b.getStatus() != BookingStatus.CONFIRMED) {
            throw new AppException(ErrorCode.INVALID_STATE, "A booking that is " + b.getStatus() + " cannot be cancelled");
        }
        rentals.lockById(b.getRentalListingId()); // same lock order as every other booking write
        b = bookings.lockById(id).orElseThrow();
        CancellationPreview p = previewFor(b);
        boolean paid = b.getStatus() == BookingStatus.CONFIRMED;
        Payment pay = paid ? payments.latestSucceeded(id) : null;
        b.setStatus(BookingStatus.CANCELLED);
        b.setHoldExpiresAt(null);
        b.setCancelledAt(clock.instant());
        b.setCancelReason(blank(reason) == null ? "Cancelled by renter" : reason.trim());
        if (pay != null) {
            payments.refund(pay, p.refundAmount(), Refund.Reason.CANCELLATION);
            b.setRefundAmount(p.refundAmount());
        }
        audit.recordAs(renterId, "BOOKING_CANCELLED_BY_RENTER", "RentalBooking", id, Map.of("refund", p.refundAmount().toPlainString()));
        if (paid) {
            tellPartner(b, "BOOKING_CANCELLED", "Booking cancelled by the renter", "Booking " + b.getBookingRef() + " was cancelled. The dates are free again.");
        }
        return map(b, renterId, false);
    }

    @Transactional(readOnly = true)
    public Receipt receipt(UUID renterId, UUID id) {
        RentalBooking b = owned(renterId, id);
        Payment pay = payments.latestSucceeded(id);
        if (pay == null) {
            throw new AppException(ErrorCode.INVALID_STATE, "There is no payment for this booking yet");
        }
        RentalListing l = rentals.findAllWithVehicle(List.of(b.getRentalListingId())).get(0);
        User renter = users.findById(renterId).orElseThrow();
        String partner = rentalQueries.summaries(List.of(l)).get(0).partner().name();
        String notice = pay.getGateway() == Payment.Gateway.DEV_SIMULATED
                ? "DEVELOPMENT RECEIPT: this payment was simulated. No money was charged and this is not a tax invoice." : "Thank you for booking with AutoHive.";
        return new Receipt(pay.getReceiptNo(), b.getBookingRef(), pay.getVerifiedAt(), l.getTitle(), partner, renter.getProfile().getFullName(), b.getStartAt(), b.getEndAt(),
                quote(b), pay.getAmount(), b.getRefundAmount(), pay.getGateway().name(), notice);
    }

    // ================================================================== partner (host)

    @Transactional(readOnly = true)
    public List<BookingDto> forPartner(UUID partnerId, BookingStatus status) {
        return bookings.findForPartner(partnerId).stream().filter(b -> status == null || b.getStatus() == status).map(b -> map(b, partnerId, true)).toList();
    }

    /** noRollbackFor: if the dates were taken in the meantime the request is cancelled and that change must be saved. */
    @Transactional(noRollbackFor = AppException.class)
    public BookingDto approve(UUID partnerId, UUID id) {
        RentalBooking probe = ownedByPartner(partnerId, id);
        rentals.lockById(probe.getRentalListingId());
        RentalBooking b = bookings.lockById(id).orElseThrow();
        if (b.getStatus() != BookingStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only requests awaiting approval can be approved");
        }
        Instant now = clock.instant();
        availability.expireHoldsFor(b.getRentalListingId(), now);
        if (b.getStartAt().isBefore(now) || availability.blackoutOverlaps(b.getRentalListingId(), b.getStartAt(), b.getEndAt())
                || availability.blockingBookingOverlaps(b.getRentalListingId(), b.getStartAt(), b.getEndAt(), now, b.getId())) {
            b.setStatus(BookingStatus.CANCELLED);
            b.setCancelledAt(now);
            b.setCancelReason("The car is no longer available for these dates");
            throw unavailable();
        }
        b.setStatus(BookingStatus.PAYMENT_PENDING);
        b.setApprovedAt(now);
        b.setHoldExpiresAt(now.plus(Duration.ofMinutes(rules.rental().approvalPaymentWindowMinutes())));
        try {
            bookings.saveAndFlush(b);
        } catch (DataIntegrityViolationException e) {
            throw unavailable();
        }
        audit.recordAs(partnerId, "BOOKING_APPROVED", "RentalBooking", id, null);
        tellRenter(b, "BOOKING_APPROVED", "Your request was approved", "Complete your details and pay within " + rules.rental().approvalPaymentWindowMinutes() + " minutes to confirm the car.");
        return map(b, partnerId, true);
    }

    @Transactional
    public BookingDto reject(UUID partnerId, UUID id, String reason) {
        RentalBooking b = ownedByPartner(partnerId, id);
        if (b.getStatus() != BookingStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only requests awaiting approval can be declined");
        }
        b.setStatus(BookingStatus.CANCELLED);
        b.setCancelledAt(clock.instant());
        b.setCancelReason(blank(reason) == null ? "Declined by the host" : reason.trim());
        audit.recordAs(partnerId, "BOOKING_DECLINED", "RentalBooking", id, null);
        tellRenter(b, "BOOKING_DECLINED", "Your request was declined", b.getCancelReason());
        return map(b, partnerId, true);
    }

    /** Host cancels a booking they cannot honour: the renter gets everything back. */
    @Transactional
    public BookingDto cancelByPartner(UUID partnerId, UUID id, String reason) {
        RentalBooking probe = ownedByPartner(partnerId, id);
        rentals.lockById(probe.getRentalListingId());
        RentalBooking b = bookings.lockById(id).orElseThrow();
        if (b.getStatus() != BookingStatus.CONFIRMED && b.getStatus() != BookingStatus.PAYMENT_PENDING && b.getStatus() != BookingStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_STATE, "A booking that is " + b.getStatus() + " cannot be cancelled");
        }
        boolean paid = b.getStatus() == BookingStatus.CONFIRMED;
        b.setStatus(BookingStatus.CANCELLED);
        b.setHoldExpiresAt(null);
        b.setCancelledAt(clock.instant());
        b.setCancelReason("Cancelled by the host" + (blank(reason) == null ? "" : ": " + reason.trim()));
        if (paid) {
            Payment pay = payments.latestSucceeded(id);
            if (pay != null) {
                payments.refund(pay, b.getTotalAmount(), Refund.Reason.CANCELLATION);
                b.setRefundAmount(b.getTotalAmount());
            }
        }
        audit.recordAs(partnerId, "BOOKING_CANCELLED_BY_HOST", "RentalBooking", id, null);
        tellRenter(b, "BOOKING_CANCELLED", "The host cancelled your booking", paid ? "You will get a full refund including the deposit." : "Nothing was charged.");
        return map(b, partnerId, true);
    }

    @Transactional
    public BookingDto handover(UUID partnerId, UUID id, int odometer) {
        RentalBooking b = ownedByPartner(partnerId, id);
        Instant now = clock.instant();
        if (b.getStatus() != BookingStatus.CONFIRMED) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only confirmed bookings can be handed over");
        }
        if (now.isBefore(b.getStartAt().minus(Duration.ofHours(2))) || !now.isBefore(b.getEndAt())) {
            throw new AppException(ErrorCode.INVALID_STATE, "Handover is possible from 2 hours before pickup until the return time");
        }
        b.setStatus(BookingStatus.ACTIVE);
        b.setOdometerStart(odometer);
        audit.recordAs(partnerId, "BOOKING_HANDOVER", "RentalBooking", id, Map.of("odometer", odometer));
        return map(b, partnerId, true);
    }

    @Transactional
    public BookingDto returnVehicle(UUID partnerId, UUID id, int odometer) {
        RentalBooking b = ownedByPartner(partnerId, id);
        if (b.getStatus() != BookingStatus.ACTIVE) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only rentals in progress can be completed");
        }
        if (b.getOdometerStart() != null && odometer < b.getOdometerStart()) {
            throw AppException.fieldError("odometer", "Return reading cannot be lower than the pickup reading");
        }
        b.setStatus(BookingStatus.COMPLETED);
        b.setOdometerEnd(odometer);
        b.setActualReturnAt(clock.instant());
        audit.recordAs(partnerId, "BOOKING_COMPLETED", "RentalBooking", id, Map.of("odometer", odometer));
        tellRenter(b, "BOOKING_COMPLETED", "Rental completed", "Thanks for renting. Tell others how it went by leaving a review.");
        return map(b, partnerId, true);
    }

    /** Licence details are only visible to the host once the booking is paid and confirmed, and every view is audited. */
    @Transactional
    public LicenceView licenceForPartner(UUID partnerId, UUID id) {
        RentalBooking b = ownedByPartner(partnerId, id);
        if (b.getStatus() != BookingStatus.CONFIRMED && b.getStatus() != BookingStatus.ACTIVE && b.getStatus() != BookingStatus.COMPLETED) {
            throw AppException.forbidden("Licence details are shared once the booking is confirmed");
        }
        audit.recordAs(partnerId, "LICENCE_VIEWED", "RentalBooking", id, null);
        String url = b.getLicenceDocKey() == null ? null : storage.presignDownload(Bucket.PRIVATE, b.getLicenceDocKey(), Duration.ofMinutes(2));
        return new LicenceView(b.getLicenceNumberEnc() == null ? null : encryptor.decrypt(b.getLicenceNumberEnc()), url, b.getDriverName());
    }

    // ================================================================== shared

    private CancellationPreview previewFor(RentalBooking b) {
        Instant now = clock.instant();
        long hours = Duration.between(now, b.getStartAt()).toHours();
        if (b.getStatus() != BookingStatus.CONFIRMED) {
            boolean open = b.getStatus() == BookingStatus.PENDING || b.getStatus() == BookingStatus.PAYMENT_PENDING;
            return new CancellationPreview(open, hours, BigDecimal.ZERO, BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2),
                    open ? "Nothing has been paid, so there is nothing to refund." : "This booking can no longer be cancelled.");
        }
        BigDecimal percent = pricing.refundPercent(now, b.getStartAt());
        BigDecimal charge = b.getBaseAmount().add(b.getPlatformFee()).add(b.getGstAmount());
        BigDecimal refundCharge = RentalPricing.money(charge.multiply(percent).divide(BigDecimal.valueOf(100), 4, java.math.RoundingMode.HALF_UP));
        BigDecimal total = refundCharge.add(b.getDepositAmount());
        return new CancellationPreview(true, Math.max(hours, 0), percent, total, b.getDepositAmount(),
                percent.compareTo(BigDecimal.valueOf(100)) >= 0 ? "Full refund of the rental charge and deposit."
                        : "You get " + percent.stripTrailingZeros().toPlainString() + "% of the rental charge back, plus your full security deposit. Refund tiers are development assumptions.");
    }

    private RentalBooking owned(UUID renterId, UUID id) {
        return bookings.findById(id).filter(b -> b.getRenterId().equals(renterId)).orElseThrow(() -> AppException.notFound("Booking"));
    }

    private RentalBooking ownedByPartner(UUID partnerId, UUID id) {
        RentalBooking b = bookings.findById(id).orElseThrow(() -> AppException.notFound("Booking"));
        rentals.findById(b.getRentalListingId()).filter(r -> r.getPartnerId().equals(partnerId)).orElseThrow(() -> AppException.notFound("Booking"));
        return b;
    }

    private static void requireOpen(RentalBooking b) {
        if (!OPEN.contains(b.getStatus())) {
            throw new AppException(ErrorCode.INVALID_STATE, "This booking can no longer be edited");
        }
    }

    private RentalLocation location(RentalListing l, UUID locationId, boolean pickup) {
        RentalLocation loc = locations.findById(locationId).filter(x -> x.getRentalListingId().equals(l.getId())).orElseThrow(() -> AppException.fieldError(pickup ? "pickupLocationId" : "dropLocationId", "Choose one of this car's locations"));
        if (pickup ? !loc.isPickup() : !loc.isDropoff()) {
            throw AppException.fieldError(pickup ? "pickupLocationId" : "dropLocationId", pickup ? "This location is not a pickup point" : "This location is not a drop-off point");
        }
        return loc;
    }

    private static AppException unavailable() {
        return new AppException(ErrorCode.VEHICLE_UNAVAILABLE, "Sorry, this car was just booked for those dates. Please choose different dates or another car.");
    }

    private static String randomRef() {
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(REF_ALPHABET.charAt(RANDOM.nextInt(REF_ALPHABET.length())));
        }
        return sb.toString();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private QuoteDto quote(RentalBooking b) {
        return json.convertValue(b.getPriceBreakdown(), QuoteDto.class);
    }

    private BookingDto map(RentalBooking b, UUID viewerId, boolean hostView) {
        RentalListing l = rentals.findAllWithVehicle(List.of(b.getRentalListingId())).get(0);
        var summary = rentalQueries.summaries(List.of(l)).get(0);
        List<RentalLocation> locs = locations.findByRentalListingIdOrderByName(l.getId());
        var pickup = locs.stream().filter(x -> x.getId().equals(b.getPickupLocationId())).findFirst().map(RentalQueryService::location).orElse(null);
        var drop = locs.stream().filter(x -> x.getId().equals(b.getDropLocationId())).findFirst().map(RentalQueryService::location).orElse(null);
        Payment pay = payments.latestSucceeded(b.getId());
        RenterInfo renter = null;
        if (hostView) {
            User u = users.findById(b.getRenterId()).orElse(null);
            boolean shareContact = b.getStatus() == BookingStatus.CONFIRMED || b.getStatus() == BookingStatus.ACTIVE || b.getStatus() == BookingStatus.COMPLETED;
            renter = u == null ? null : new RenterInfo(u.getProfile().getFullName(), shareContact ? u.getPhone() : null);
        }
        VehicleImage cover = images.findByVehicleIdOrderByPosition(l.getVehicle().getId()).stream().findFirst().orElse(null);
        return new BookingDto(b.getId(), b.getBookingRef(), b.getStatus(),
                new RentalRef(l.getId(), l.getTitle(), l.getCity(), cover == null ? null : listingMapper.image(cover), summary.partner().name(), l.getBookingMode()),
                pickup, drop, b.getStartAt(), b.getEndAt(), b.getHoldExpiresAt(), quote(b), b.getDriverName(), b.getDriverPhone(), b.getLicenceDocKey() != null,
                b.getTermsAcceptedAt() != null, b.getCancelReason(), b.getRefundAmount(), b.getCreatedAt(), pay == null ? null : pay.getGateway().name(), pay != null,
                pay == null ? null : pay.getReceiptNo(), b.getOdometerStart(), b.getOdometerEnd(), renter);
    }
}
