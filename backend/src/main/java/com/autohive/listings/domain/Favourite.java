package com.autohive.listings.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "favourites")
@Getter
@Setter
@NoArgsConstructor
public class Favourite {
    @EmbeddedId private FavouriteId id;

    @Column(name = "price_at_save")
    private BigDecimal priceAtSave;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public Favourite(FavouriteId id, BigDecimal priceAtSave) {
        this.id = id;
        this.priceAtSave = priceAtSave;
    }
}
