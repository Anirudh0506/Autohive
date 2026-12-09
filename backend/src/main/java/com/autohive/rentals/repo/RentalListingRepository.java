package com.autohive.rentals.repo;

import com.autohive.rentals.domain.RentalListing;
import com.autohive.rentals.domain.RentalStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RentalListingRepository extends JpaRepository<RentalListing, UUID>, JpaSpecificationExecutor<RentalListing> {

    /** Row lock that serialises every booking write for one vehicle. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RentalListing r where r.id = :id")
    Optional<RentalListing> lockById(UUID id);

    @Query("select r from RentalListing r join fetch r.vehicle v join fetch v.variant va join fetch va.model m join fetch m.brand where r.id in :ids")
    List<RentalListing> findAllWithVehicle(Collection<UUID> ids);

    @Query(value = "select r from RentalListing r join fetch r.vehicle v join fetch v.variant va join fetch va.model m join fetch m.brand where r.partnerId = :partnerId",
            countQuery = "select count(r) from RentalListing r where r.partnerId = :partnerId")
    Page<RentalListing> findByPartner(UUID partnerId, Pageable pageable);

    @Query(value = "select r from RentalListing r join fetch r.vehicle v join fetch v.variant va join fetch va.model m join fetch m.brand where r.status = :status",
            countQuery = "select count(r) from RentalListing r where r.status = :status")
    Page<RentalListing> findByStatus(RentalStatus status, Pageable pageable);

    long countByStatus(RentalStatus status);

    long countByPartnerIdAndStatus(UUID partnerId, RentalStatus status);
}
