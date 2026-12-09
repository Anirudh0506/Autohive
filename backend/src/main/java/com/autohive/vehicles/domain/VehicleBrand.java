package com.autohive.vehicles.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "vehicle_brands")
@Getter
@Setter
@NoArgsConstructor
public class VehicleBrand {
    @Id private UUID id;
    private String name;
    private String slug;
    private boolean popular;

    @Column(name = "display_order")
    private int displayOrder;
}
