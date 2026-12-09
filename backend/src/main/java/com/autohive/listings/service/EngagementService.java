package com.autohive.listings.service;

import com.autohive.common.audit.AuditService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.config.BusinessRulesProperties;
import com.autohive.listings.domain.Favourite;
import com.autohive.listings.domain.FavouriteId;
import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.domain.SaleListing;
import com.autohive.listings.domain.SellerEnquiry;
import com.autohive.listings.domain.TestDriveRequest;
import com.autohive.listings.dto.ListingDtos.ListingSummary;
import com.autohive.listings.dto.SellDtos.EnquiryRequest;
import com.autohive.listings.dto.SellDtos.FavouriteDto;
import com.autohive.listings.dto.SellDtos.ListingRef;
import com.autohive.listings.dto.SellDtos.MyEnquiryDto;
import com.autohive.listings.dto.SellDtos.MyTestDriveDto;
import com.autohive.listings.dto.SellDtos.SellerEnquiryDto;
import com.autohive.listings.dto.SellDtos.SellerTestDriveDto;
import com.autohive.listings.dto.SellDtos.TestDriveBody;
import com.autohive.listings.repo.FavouriteRepository;
import com.autohive.listings.repo.SaleListingRepository;
import com.autohive.listings.repo.SellerEnquiryRepository;
import com.autohive.listings.repo.TestDriveRepository;
import com.autohive.users.domain.User;
import com.autohive.users.repo.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Favourites, enquiries/callbacks and test drives: the buyer's actions and the seller's inbox. */
@Service
public class EngagementService {

    private static final Set<TestDriveRequest.Status> OPEN = EnumSet.of(TestDriveRequest.Status.REQUESTED, TestDriveRequest.Status.ACCEPTED);

    private final SaleListingRepository listings;
    private final FavouriteRepository favourites;
    private final SellerEnquiryRepository enquiries;
    private final TestDriveRepository drives;
    private final UserRepository users;
    private final ListingMapper mapper;
    private final BusinessRulesProperties rules;
    private final AuditService audit;
    private final Clock clock;

    public EngagementService(SaleListingRepository listings, FavouriteRepository favourites, SellerEnquiryRepository enquiries,
                             TestDriveRepository drives, UserRepository users, ListingMapper mapper, BusinessRulesProperties rules,
                             AuditService audit, Clock clock) {
        this.listings = listings;
        this.favourites = favourites;
        this.enquiries = enquiries;
        this.drives = drives;
        this.users = users;
        this.mapper = mapper;
        this.rules = rules;
        this.audit = audit;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ favourites

    @Transactional
    public void addFavourite(UUID userId, UUID listingId) {
        SaleListing l = activeListing(listingId);
        FavouriteId id = new FavouriteId(userId, listingId);
        if (!favourites.existsById(id)) {
            favourites.save(new Favourite(id, l.getAskingPrice()));
        }
    }

    @Transactional
    public void removeFavourite(UUID userId, UUID listingId) {
        FavouriteId id = new FavouriteId(userId, listingId);
        if (favourites.existsById(id)) {
            favourites.deleteById(id);
        }
    }

    @Transactional(readOnly = true)
    public List<UUID> favouriteIds(UUID userId) {
        return favourites.listingIdsOf(userId);
    }

    @Transactional(readOnly = true)
    public List<FavouriteDto> favourites(UUID userId) {
        List<Favourite> favs = favourites.findByUser(userId);
        if (favs.isEmpty()) {
            return List.of();
        }
        Map<UUID, SaleListing> byId = listings.findAllWithVehicle(favs.stream().map(f -> f.getId().getListingId()).toList()).stream()
                .filter(l -> l.getStatus() == ListingStatus.ACTIVE).collect(Collectors.toMap(SaleListing::getId, l -> l));
        List<SaleListing> ordered = favs.stream().map(f -> byId.get(f.getId().getListingId())).filter(java.util.Objects::nonNull).toList();
        Map<UUID, ListingSummary> summaries = mapper.toSummaries(ordered).stream().collect(Collectors.toMap(ListingSummary::id, s -> s));
        return favs.stream().filter(f -> summaries.containsKey(f.getId().getListingId())).map(f -> {
            ListingSummary s = summaries.get(f.getId().getListingId());
            return new FavouriteDto(s, f.getPriceAtSave(), f.getCreatedAt(), s.price().compareTo(f.getPriceAtSave()) < 0);
        }).toList();
    }

    // ------------------------------------------------------------------ buyer: enquiries and test drives

    @Transactional
    public MyEnquiryDto enquire(UUID buyerId, UUID listingId, EnquiryRequest req) {
        SaleListing l = activeListing(listingId);
        notOwn(buyerId, l);
        SellerEnquiry.Kind kind = req.kind() == null ? SellerEnquiry.Kind.ENQUIRY : req.kind();
        String message = req.message() == null ? "" : req.message().trim();
        if (kind == SellerEnquiry.Kind.ENQUIRY && message.length() < 5) {
            throw AppException.fieldError("message", "Write a short message for the seller");
        }
        if (enquiries.countByListingIdAndBuyerIdAndCreatedAtAfter(listingId, buyerId, clock.instant().minus(Duration.ofHours(24))) >= 3) {
            throw new AppException(ErrorCode.RATE_LIMITED, "You have already contacted this seller several times today");
        }
        User buyer = users.findById(buyerId).orElseThrow(() -> AppException.notFound("User"));
        SellerEnquiry e = new SellerEnquiry();
        e.setListingId(listingId);
        e.setBuyerId(buyerId);
        e.setKind(kind);
        e.setMessage(message.isEmpty() ? null : message);
        e.setContactPhone(buyer.getPhone());
        enquiries.save(e);
        return myEnquiry(e, refs(List.of(listingId)));
    }

    @Transactional
    public MyTestDriveDto requestTestDrive(UUID buyerId, UUID listingId, TestDriveBody body) {
        SaleListing l = activeListing(listingId);
        notOwn(buyerId, l);
        Instant now = clock.instant();
        Instant earliest = now.plus(Duration.ofHours(rules.resale().testDriveMinNoticeHours()));
        if (body.preferredAt().isBefore(earliest)) {
            throw AppException.fieldError("preferredAt", "Choose a time at least " + rules.resale().testDriveMinNoticeHours() + " hours from now");
        }
        if (body.preferredAt().isAfter(now.plus(Duration.ofDays(30)))) {
            throw AppException.fieldError("preferredAt", "Choose a time within the next 30 days");
        }
        if (drives.existsByListingIdAndBuyerIdAndStatusIn(listingId, buyerId, OPEN)) {
            throw AppException.conflict("You already have an open test-drive request for this car");
        }
        TestDriveRequest t = new TestDriveRequest();
        t.setListingId(listingId);
        t.setBuyerId(buyerId);
        t.setPreferredAt(body.preferredAt());
        t.setNote(body.note() == null || body.note().isBlank() ? null : body.note().trim());
        drives.save(t);
        return myDrive(t, refs(List.of(listingId)));
    }

    @Transactional(readOnly = true)
    public List<MyEnquiryDto> myEnquiries(UUID buyerId) {
        List<SellerEnquiry> list = enquiries.findByBuyerIdOrderByCreatedAtDesc(buyerId);
        Map<UUID, ListingRef> refs = refs(list.stream().map(SellerEnquiry::getListingId).toList());
        return list.stream().map(e -> myEnquiry(e, refs)).toList();
    }

    @Transactional(readOnly = true)
    public List<MyTestDriveDto> myTestDrives(UUID buyerId) {
        List<TestDriveRequest> list = drives.findByBuyerIdOrderByPreferredAtDesc(buyerId);
        Map<UUID, ListingRef> refs = refs(list.stream().map(TestDriveRequest::getListingId).toList());
        return list.stream().map(t -> myDrive(t, refs)).toList();
    }

    @Transactional
    public MyTestDriveDto cancelTestDrive(UUID buyerId, UUID id) {
        TestDriveRequest t = drives.findById(id).filter(x -> x.getBuyerId().equals(buyerId)).orElseThrow(() -> AppException.notFound("Test drive"));
        if (!OPEN.contains(t.getStatus())) {
            throw new AppException(ErrorCode.INVALID_STATE, "This request can no longer be cancelled");
        }
        t.setStatus(TestDriveRequest.Status.CANCELLED);
        return myDrive(t, refs(List.of(t.getListingId())));
    }

    // ------------------------------------------------------------------ seller inbox

    @Transactional(readOnly = true)
    public List<SellerEnquiryDto> sellerEnquiries(UUID sellerId) {
        List<SellerEnquiry> list = enquiries.findForSeller(sellerId);
        Map<UUID, ListingRef> refs = refs(list.stream().map(SellerEnquiry::getListingId).toList());
        Map<UUID, String> names = buyerNames(list.stream().map(SellerEnquiry::getBuyerId).toList());
        return list.stream().map(e -> new SellerEnquiryDto(e.getId(), refs.get(e.getListingId()), names.get(e.getBuyerId()), e.getContactPhone(), e.getKind(),
                e.getMessage(), e.getStatus(), e.getReply(), e.getCreatedAt(), e.getRepliedAt())).toList();
    }

    @Transactional
    public SellerEnquiryDto reply(UUID sellerId, UUID enquiryId, String reply) {
        SellerEnquiry e = enquiries.findById(enquiryId).orElseThrow(() -> AppException.notFound("Enquiry"));
        ownedBy(sellerId, e.getListingId());
        e.setReply(reply.trim());
        e.setStatus(SellerEnquiry.Status.RESPONDED);
        e.setRepliedAt(clock.instant());
        return sellerEnquiries(sellerId).stream().filter(x -> x.id().equals(enquiryId)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<SellerTestDriveDto> sellerTestDrives(UUID sellerId) {
        List<TestDriveRequest> list = drives.findForSeller(sellerId);
        Map<UUID, ListingRef> refs = refs(list.stream().map(TestDriveRequest::getListingId).toList());
        Map<UUID, User> buyers = users.findAllById(list.stream().map(TestDriveRequest::getBuyerId).distinct().toList()).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        return list.stream().map(t -> {
            User b = buyers.get(t.getBuyerId());
            return new SellerTestDriveDto(t.getId(), refs.get(t.getListingId()), b == null ? "Buyer" : b.getProfile().getFullName(), b == null ? null : b.getPhone(),
                    t.getPreferredAt(), t.getNote(), t.getStatus(), t.getSellerNote(), t.getCreatedAt());
        }).toList();
    }

    @Transactional
    public void decideTestDrive(UUID sellerId, UUID id, TestDriveRequest.Status next, String note) {
        TestDriveRequest t = drives.findById(id).orElseThrow(() -> AppException.notFound("Test drive"));
        ownedBy(sellerId, t.getListingId());
        boolean ok = switch (t.getStatus()) {
            case REQUESTED -> next == TestDriveRequest.Status.ACCEPTED || next == TestDriveRequest.Status.DECLINED;
            case ACCEPTED -> next == TestDriveRequest.Status.COMPLETED || next == TestDriveRequest.Status.DECLINED;
            default -> false;
        };
        if (!ok) {
            throw new AppException(ErrorCode.INVALID_STATE, "A request that is " + t.getStatus() + " cannot become " + next);
        }
        t.setStatus(next);
        t.setSellerNote(note == null || note.isBlank() ? null : note.trim());
        audit.recordAs(sellerId, "TEST_DRIVE_" + next, "TestDriveRequest", id, null);
    }

    // ------------------------------------------------------------------ helpers

    private SaleListing activeListing(UUID id) {
        return listings.findAllWithVehicle(List.of(id)).stream().findFirst().filter(l -> l.getStatus() == ListingStatus.ACTIVE)
                .orElseThrow(() -> AppException.notFound("Listing"));
    }

    private static void notOwn(UUID userId, SaleListing l) {
        if (l.getSellerId().equals(userId)) {
            throw new AppException(ErrorCode.INVALID_STATE, "This is your own listing");
        }
    }

    private void ownedBy(UUID sellerId, UUID listingId) {
        listings.findById(listingId).filter(l -> l.getSellerId().equals(sellerId)).orElseThrow(() -> AppException.notFound("Request"));
    }

    private Map<UUID, String> buyerNames(Collection<UUID> ids) {
        Map<UUID, String> out = new HashMap<>();
        users.findAllById(ids.stream().distinct().toList()).forEach(u -> out.put(u.getId(), u.getProfile().getFullName()));
        return out;
    }

    private Map<UUID, ListingRef> refs(Collection<UUID> listingIds) {
        List<UUID> ids = listingIds.stream().distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<UUID, ListingRef> out = new HashMap<>();
        List<SaleListing> found = listings.findAllWithVehicle(ids);
        mapper.toSummaries(found).forEach(s -> out.put(s.id(), new ListingRef(s.id(), s.title(), s.cover())));
        return out;
    }

    private MyEnquiryDto myEnquiry(SellerEnquiry e, Map<UUID, ListingRef> refs) {
        return new MyEnquiryDto(e.getId(), refs.get(e.getListingId()), e.getKind(), e.getMessage(), e.getStatus(), e.getReply(), e.getCreatedAt(), e.getRepliedAt());
    }

    private MyTestDriveDto myDrive(TestDriveRequest t, Map<UUID, ListingRef> refs) {
        return new MyTestDriveDto(t.getId(), refs.get(t.getListingId()), t.getPreferredAt(), t.getNote(), t.getStatus(), t.getSellerNote(), t.getCreatedAt());
    }
}
