package com.autohive.vehicles.repo;

import com.autohive.vehicles.domain.VehicleModel;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleModelRepository extends JpaRepository<VehicleModel, UUID> {
    List<VehicleModel> findByBrandSlugOrderByName(String brandSlug);
}
