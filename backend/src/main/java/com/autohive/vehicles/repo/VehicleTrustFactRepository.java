package com.autohive.vehicles.repo;

import com.autohive.vehicles.domain.VehicleFactId;
import com.autohive.vehicles.domain.VehicleTrustFact;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VehicleTrustFactRepository extends JpaRepository<VehicleTrustFact, VehicleFactId> {
    @Query("select f from VehicleTrustFact f where f.id.vehicleId = :vehicleId")
    List<VehicleTrustFact> findByVehicle(UUID vehicleId);

    @Query("select f from VehicleTrustFact f where f.id.vehicleId in :vehicleIds")
    List<VehicleTrustFact> findByVehicles(Collection<UUID> vehicleIds);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from VehicleTrustFact f where f.id.vehicleId = :vehicleId and f.provenance = com.autohive.vehicles.domain.Provenance.SELLER_PROVIDED")
    void deleteSellerProvided(UUID vehicleId);
}
