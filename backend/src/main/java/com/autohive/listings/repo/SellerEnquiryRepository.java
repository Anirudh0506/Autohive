package com.autohive.listings.repo;

import com.autohive.listings.domain.SellerEnquiry;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SellerEnquiryRepository extends JpaRepository<SellerEnquiry, UUID> {
    @Query("select e from SellerEnquiry e where e.listingId in (select l.id from SaleListing l where l.sellerId = :sellerId) order by e.createdAt desc")
    List<SellerEnquiry> findForSeller(UUID sellerId);

    List<SellerEnquiry> findByBuyerIdOrderByCreatedAtDesc(UUID buyerId);

    long countByListingId(UUID listingId);

    long countByListingIdAndBuyerIdAndCreatedAtAfter(UUID listingId, UUID buyerId, java.time.Instant after);

    @Query("select count(e) from SellerEnquiry e where e.status = 'NEW' and e.listingId in (select l.id from SaleListing l where l.sellerId = :sellerId)")
    long countNewForSeller(UUID sellerId);
}
