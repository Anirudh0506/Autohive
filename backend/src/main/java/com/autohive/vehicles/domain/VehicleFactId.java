package com.autohive.vehicles.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
public class VehicleFactId implements Serializable {
    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Column(name = "fact_key")
    private String factKey;

    public VehicleFactId(UUID vehicleId, FactKey key) {
        this.vehicleId = vehicleId;
        this.factKey = key.name();
    }
}
