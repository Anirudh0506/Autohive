package com.autohive.vehicles.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "vehicle_trust_facts")
@Getter
@Setter
@NoArgsConstructor
public class VehicleTrustFact {
    @EmbeddedId private VehicleFactId id;

    @Enumerated(EnumType.STRING)
    private Provenance provenance;

    private String value;

    @Column(name = "verified_by")
    private UUID verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    public VehicleTrustFact(UUID vehicleId, FactKey key, Provenance provenance, String value) {
        this.id = new VehicleFactId(vehicleId, key);
        this.provenance = provenance;
        this.value = value;
    }
}
