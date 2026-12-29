package com.autohive.listings.repo;

import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.domain.SaleListing;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SaleListingRepository extends JpaRepository<SaleListing, UUID>, JpaSpecificationExecutor<SaleListing> {

    @Query("select l from SaleListing l join fetch l.vehicle v join fetch v.variant va join fetch va.model m join fetch m.brand "
            + "where l.id in :ids")
    List<SaleListing> findAllWithVehicle(Collection<UUID> ids);

    @Query(value = "select l from SaleListing l join fetch l.vehicle v join fetch v.variant va join fetch va.model m join fetch m.brand "
            + "where l.sellerId = :sellerId and (:status is null or l.status = :status)",
            countQuery = "select count(l) from SaleListing l where l.sellerId = :sellerId and (:status is null or l.status = :status)")
    Page<SaleListing> findBySeller(UUID sellerId, ListingStatus status, Pageable pageable);

    @Query(value = "select l from SaleListing l join fetch l.vehicle v join fetch v.variant va join fetch va.model m join fetch m.brand "
            + "where l.status = :status",
            countQuery = "select count(l) from SaleListing l where l.status = :status")
    Page<SaleListing> findByStatus(ListingStatus status, Pageable pageable);

    /** Candidate pool for recommendations: active cars not owned by the user, newest first. */
    @Query("select l from SaleListing l join fetch l.vehicle v join fetch v.variant va join fetch va.model m join fetch m.brand "
            + "where l.status = com.autohive.listings.domain.ListingStatus.ACTIVE and l.deletedAt is null and l.sellerId <> :userId order by l.publishedAt desc")
    List<SaleListing> activeNotOwnedBy(UUID userId, Pageable pageable);
    long countBySellerIdAndStatus(UUID sellerId, ListingStatus status);

    @Query("select coalesce(sum(l.viewCount), 0) from SaleListing l where l.sellerId = :sellerId")
    long totalViews(UUID sellerId);

    @Modifying
    @Query("update SaleListing l set l.viewCount = l.viewCount + 1 where l.id = :id")
    void incrementViews(UUID id);

    @Query("select count(l) from SaleListing l where l.status = 'ACTIVE'")
    long countActive();

    @Query("select l.city, count(l) from SaleListing l where l.status = 'ACTIVE' group by l.city order by count(l) desc, l.city")
    List<Object[]> cityCounts();

    @Query("select count(l) from SaleListing l where l.status = 'ACTIVE' and l.askingPrice >= :min and (:max is null or l.askingPrice < :max)")
    long countInBudget(BigDecimal min, BigDecimal max);

    @Query("select b.slug, count(l) from SaleListing l join l.vehicle v join v.variant va join va.model m join m.brand b "
            + "where l.status = 'ACTIVE' group by b.slug")
    List<Object[]> brandCounts();
}
