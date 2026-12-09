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
@Table(name = "seller_enquiries")
@Getter
@Setter
@NoArgsConstructor
public class SellerEnquiry extends BaseEntity {
    public enum Kind { ENQUIRY, CALLBACK }

    public enum Status { NEW, RESPONDED, CLOSED }

    @Column(name = "listing_id")
    private UUID listingId;

    @Column(name = "buyer_id")
    private UUID buyerId;

    @Enumerated(EnumType.STRING)
    private Kind kind = Kind.ENQUIRY;

    private String message;

    @Column(name = "contact_phone")
    private String contactPhone;

    @Enumerated(EnumType.STRING)
    private Status status = Status.NEW;

    private String reply;

    @Column(name = "replied_at")
    private Instant repliedAt;
}
