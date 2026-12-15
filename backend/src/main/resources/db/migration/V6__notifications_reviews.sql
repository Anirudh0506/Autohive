-- AutoHive V6: in-app notifications, rental reviews, webhook de-duplication
CREATE TABLE notifications (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       varchar(40)  NOT NULL,
    title      varchar(160) NOT NULL,
    body       varchar(500) NOT NULL,
    link       varchar(200),
    read_at    timestamptz,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX ix_notifications_user_created ON notifications (user_id, created_at DESC);
CREATE INDEX ix_notifications_user_unread ON notifications (user_id) WHERE read_at IS NULL;

CREATE TABLE rental_reviews (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id        uuid         NOT NULL UNIQUE REFERENCES rental_bookings (id),
    rental_listing_id uuid         NOT NULL REFERENCES rental_listings (id),
    reviewer_id       uuid         NOT NULL REFERENCES users (id),
    rating            smallint     NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment           varchar(1000),
    created_at        timestamptz  NOT NULL DEFAULT now(),
    updated_at        timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX ix_rental_reviews_listing ON rental_reviews (rental_listing_id, created_at DESC);

ALTER TABLE rental_listings
    ADD COLUMN rating_avg    numeric(3, 2),
    ADD COLUMN review_count  int NOT NULL DEFAULT 0;

-- Each provider webhook event is processed once (providers retry deliveries).
CREATE TABLE webhook_events (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    provider    varchar(20)  NOT NULL,
    event_id    varchar(120) NOT NULL,
    event_type  varchar(60)  NOT NULL,
    received_at timestamptz  NOT NULL DEFAULT now(),
    UNIQUE (provider, event_id)
);
