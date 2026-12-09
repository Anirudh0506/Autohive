package com.autohive.vehicles.domain;

import com.autohive.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "vehicle_documents")
@Getter
@Setter
@NoArgsConstructor
public class VehicleDocument extends BaseEntity {
    public enum Type { RC, INSURANCE, PUC, SERVICE_HISTORY, OWNERSHIP_AUTH, OTHER }

    public enum Status { UPLOADED, VERIFIED, REJECTED }

    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private Type type;

    @Column(name = "storage_key")
    private String storageKey;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private Status status = Status.UPLOADED;

    @Column(name = "verified_by")
    private UUID verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "reject_reason")
    private String rejectReason;
}
