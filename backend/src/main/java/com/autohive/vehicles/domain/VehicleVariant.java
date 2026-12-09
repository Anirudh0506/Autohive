package com.autohive.vehicles.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "vehicle_variants")
@Getter
@Setter
@NoArgsConstructor
public class VehicleVariant {
    @Id private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "model_id")
    private VehicleModel model;

    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type")
    private FuelType fuelType;

    @Enumerated(EnumType.STRING)
    private Transmission transmission;

    @Column(name = "engine_cc")
    private Integer engineCc;

    @Column(name = "mileage_kmpl")
    private BigDecimal mileageKmpl;

    @Column(name = "power_ps")
    private Integer powerPs;

    private short seats;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "safety_features")
    private List<String> safetyFeatures;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> features;
}
