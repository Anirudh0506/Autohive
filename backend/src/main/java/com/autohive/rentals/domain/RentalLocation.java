package com.autohive.rentals.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "rental_locations")
@Getter
@Setter
@NoArgsConstructor
public class RentalLocation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "rental_listing_id", nullable = false)
    private UUID rentalListingId;

    private String name;
    private String address;
    private String city;

    @Column(name = "is_pickup")
    private boolean pickup = true;

    @Column(name = "is_dropoff")
    private boolean dropoff = true;
}
