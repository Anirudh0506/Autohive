package com.autohive.listings.domain;

import com.autohive.common.BaseEntity;
import jakarta.persistence.Column;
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
@Table(name = "test_drive_requests")
@Getter
@Setter
@NoArgsConstructor
public class TestDriveRequest extends BaseEntity {
    public enum Status { REQUESTED, ACCEPTED, DECLINED, COMPLETED, CANCELLED }

    @Column(name = "listing_id")
    private UUID listingId;

    @Column(name = "buyer_id")
    private UUID buyerId;

    @Column(name = "preferred_at")
    private Instant preferredAt;

    private String note;

    @Enumerated(EnumType.STRING)
    private Status status = Status.REQUESTED;

    @Column(name = "seller_note")
    private String sellerNote;
}
