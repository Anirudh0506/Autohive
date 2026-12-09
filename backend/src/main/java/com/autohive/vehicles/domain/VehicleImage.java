package com.autohive.vehicles.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "vehicle_images")
@Getter
@Setter
@NoArgsConstructor
public class VehicleImage {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "storage_key")
    private String storageKey;

    private String url;

    @Column(name = "thumb_url")
    private String thumbUrl;

    @Enumerated(EnumType.STRING)
    private ImageKind kind = ImageKind.EXTERIOR;

    private int position;

    @Column(name = "is_cover")
    private boolean cover;

    private boolean representative;
    private String author;
    private String license;

    @Column(name = "license_url")
    private String licenseUrl;

    @Column(name = "source_url")
    private String sourceUrl;
}
