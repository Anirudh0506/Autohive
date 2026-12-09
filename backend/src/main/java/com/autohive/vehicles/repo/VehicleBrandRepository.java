package com.autohive.vehicles.repo;

import com.autohive.vehicles.domain.VehicleBrand;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleBrandRepository extends JpaRepository<VehicleBrand, UUID> {
    Optional<VehicleBrand> findBySlug(String slug);

    List<VehicleBrand> findAllByOrderByDisplayOrderAscNameAsc();
}
