package com.autohive.vehicles.repo;

import com.autohive.vehicles.domain.VehicleVariant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleVariantRepository extends JpaRepository<VehicleVariant, UUID> {
    List<VehicleVariant> findByModelIdOrderByName(UUID modelId);
}
