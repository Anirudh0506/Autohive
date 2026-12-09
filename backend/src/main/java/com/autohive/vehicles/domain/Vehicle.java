package com.autohive.vehicles.domain;

import com.autohive.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "vehicles")
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@NoArgsConstructor
public class Vehicle extends BaseEntity {

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id")
    private VehicleVariant variant;

    @Column(name = "registration_number")
    private String registrationNumber;

    @Column(name = "registration_rto")
    private String registrationRto;

    @Column(name = "manufacture_year")
    private int manufactureYear;

    @Column(name = "registration_year")
    private int registrationYear;

    @Column(name = "km_driven")
    private int kmDriven;

    @Column(name = "owners_count")
    private int ownersCount = 1;

    private String colour;

    @Column(name = "condition_notes")
    private String conditionNotes;

    @Column(name = "is_demo")
    private boolean demo;

    @Column(name = "deleted_at")
    private Instant deletedAt;
}
