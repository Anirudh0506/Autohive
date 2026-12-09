package com.autohive.listings.repo;

import com.autohive.listings.domain.Favourite;
import com.autohive.listings.domain.FavouriteId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FavouriteRepository extends JpaRepository<Favourite, FavouriteId> {
    @Query("select f from Favourite f where f.id.userId = :userId order by f.createdAt desc")
    List<Favourite> findByUser(UUID userId);

    @Query("select f.id.listingId from Favourite f where f.id.userId = :userId")
    List<UUID> listingIdsOf(UUID userId);

    @Query("select count(f) from Favourite f where f.id.listingId = :listingId")
    long countForListing(UUID listingId);

    @Query("select count(f) from Favourite f where f.id.listingId in (select l.id from SaleListing l where l.sellerId = :sellerId)")
    long countReceivedBySeller(UUID sellerId);
}
