package com.autohive.listings.repo;

import com.autohive.listings.domain.TestDriveRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TestDriveRepository extends JpaRepository<TestDriveRequest, UUID> {
    @Query("select t from TestDriveRequest t where t.listingId in (select l.id from SaleListing l where l.sellerId = :sellerId) order by t.preferredAt desc")
    List<TestDriveRequest> findForSeller(UUID sellerId);

    List<TestDriveRequest> findByBuyerIdOrderByPreferredAtDesc(UUID buyerId);

    long countByListingId(UUID listingId);

    boolean existsByListingIdAndBuyerIdAndStatusIn(UUID listingId, UUID buyerId, java.util.Collection<TestDriveRequest.Status> statuses);

    @Query("select count(t) from TestDriveRequest t where t.status = 'REQUESTED' and t.listingId in (select l.id from SaleListing l where l.sellerId = :sellerId)")
    long countPendingForSeller(UUID sellerId);
}
