package com.autohive.rentals.repo;

import com.autohive.rentals.domain.RentalLocation;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RentalLocationRepository extends JpaRepository<RentalLocation, UUID> {
    List<RentalLocation> findByRentalListingIdOrderByName(UUID rentalListingId);

    List<RentalLocation> findByRentalListingIdInOrderByName(Collection<UUID> ids);

    void deleteByRentalListingId(UUID rentalListingId);
}
