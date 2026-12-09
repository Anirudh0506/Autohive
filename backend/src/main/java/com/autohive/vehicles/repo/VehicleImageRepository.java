package com.autohive.vehicles.repo;

import com.autohive.vehicles.domain.VehicleImage;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VehicleImageRepository extends JpaRepository<VehicleImage, UUID> {
    List<VehicleImage> findByVehicleIdOrderByPosition(UUID vehicleId);

    List<VehicleImage> findByVehicleIdInOrderByPosition(Collection<UUID> vehicleIds);

    long countByVehicleId(UUID vehicleId);

    @Query("select i from VehicleImage i where i.representative = true or i.sourceUrl is not null order by i.author, i.id")
    List<VehicleImage> findAttributed();
}
