package com.autohive.listings.service;

import com.autohive.common.audit.AuditService;
import com.autohive.common.exception.AppException;
import com.autohive.common.exception.ErrorCode;
import com.autohive.common.security.CurrentUser;
import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.domain.SaleListing;
import com.autohive.listings.dto.ListingDtos.ListingDetail;
import com.autohive.listings.dto.ListingDtos.ListingSummary;
import com.autohive.listings.repo.SaleListingRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin review of sale listings. Nothing becomes visible to buyers without passing through here. */
@Service
public class ListingModerationService {

    private final SaleListingRepository listings;
    private final ListingMapper mapper;
    private final AuditService audit;
    private final Clock clock;

    public ListingModerationService(SaleListingRepository listings, ListingMapper mapper, AuditService audit, Clock clock) {
        this.listings = listings;
        this.mapper = mapper;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<ListingSummary> queue(ListingStatus status, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), Sort.by(Sort.Direction.ASC, "createdAt"));
        Page<SaleListing> p = listings.findByStatus(status == null ? ListingStatus.PENDING_REVIEW : status, pageable);
        return new PageImpl<>(mapper.toSummaries(p.getContent()), pageable, p.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ListingDetail detail(UUID id) {
        return mapper.toDetail(load(id));
    }

    @Transactional
    public ListingSummary approve(UUID id) {
        SaleListing l = load(id);
        requirePending(l);
        l.setStatus(ListingStatus.ACTIVE);
        l.setRejectReason(null);
        l.setReviewedBy(CurrentUser.id());
        l.setReviewedAt(clock.instant());
        if (l.getPublishedAt() == null) {
            l.setPublishedAt(clock.instant());
        }
        audit.record("LISTING_APPROVED", "SaleListing", id, Map.of("status", "PENDING_REVIEW"), Map.of("status", "ACTIVE"));
        return mapper.toSummary(l);
    }

    @Transactional
    public ListingSummary reject(UUID id, String reason) {
        SaleListing l = load(id);
        requirePending(l);
        l.setStatus(ListingStatus.REJECTED);
        l.setRejectReason(reason.trim());
        l.setReviewedBy(CurrentUser.id());
        l.setReviewedAt(clock.instant());
        audit.record("LISTING_REJECTED", "SaleListing", id, Map.of("status", "PENDING_REVIEW"), Map.of("status", "REJECTED", "reason", reason.trim()));
        return mapper.toSummary(l);
    }

    private SaleListing load(UUID id) {
        List<SaleListing> found = listings.findAllWithVehicle(List.of(id));
        return found.stream().findFirst().orElseThrow(() -> AppException.notFound("Listing"));
    }

    private static void requirePending(SaleListing l) {
        if (l.getStatus() != ListingStatus.PENDING_REVIEW) {
            throw new AppException(ErrorCode.INVALID_STATE, "Only listings pending review can be moderated");
        }
    }
}
