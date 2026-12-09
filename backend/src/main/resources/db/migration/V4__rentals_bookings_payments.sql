-- AutoHive V4: rental listings, availability, bookings (with overlap protection), payments, refunds

CREATE TABLE rental_listings (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id           uuid           NOT NULL UNIQUE REFERENCES vehicles (id),
    partner_id           uuid           NOT NULL REFERENCES users (id),
    title                varchar(160)   NOT NULL,
    description          text,
    city                 varchar(60)    NOT NULL,
    hourly_price         numeric(10, 2),
    daily_price          numeric(10, 2) NOT NULL,
    weekly_discount_pct  numeric(5, 2)  NOT NULL DEFAULT 0,
    security_deposit     numeric(10, 2) NOT NULL DEFAULT 0,
    km_allowance_per_day int            NOT NULL DEFAULT 250,
    excess_km_rate       numeric(8, 2)  NOT NULL DEFAULT 10,
    fuel_policy          varchar(200)   NOT NULL DEFAULT 'Return with the same fuel level as at pickup',
    min_duration_hours   int            NOT NULL DEFAULT 4,
    max_duration_days    int            NOT NULL DEFAULT 30,
    min_notice_hours     int            NOT NULL DEFAULT 2,
    booking_mode         varchar(10)    NOT NULL DEFAULT 'INSTANT',
    insurance_info       varchar(300),
    pickup_instructions  text,
    status               varchar(24)    NOT NULL DEFAULT 'DRAFT',
    reject_reason        varchar(500),
    reviewed_by          uuid REFERENCES users (id),
    reviewed_at          timestamptz,
    featured             boolean        NOT NULL DEFAULT false,
    is_demo              boolean        NOT NULL DEFAULT false,
    created_at           timestamptz    NOT NULL DEFAULT now(),
    updated_at           timestamptz    NOT NULL DEFAULT now(),
    deleted_at           timestamptz,
    CONSTRAINT ck_rent_prices CHECK (daily_price > 0 AND (hourly_price IS NULL OR hourly_price > 0) AND security_deposit >= 0),
    CONSTRAINT ck_rent_discount CHECK (weekly_discount_pct BETWEEN 0 AND 60),
    CONSTRAINT ck_rent_mode CHECK (booking_mode IN ('INSTANT', 'APPROVAL')),
    CONSTRAINT ck_rent_status CHECK (status IN ('DRAFT', 'PENDING_VERIFICATION', 'ACTIVE', 'PAUSED', 'REJECTED'))
);
CREATE INDEX ix_rent_active_city ON rental_listings (city, daily_price) WHERE status = 'ACTIVE' AND deleted_at IS NULL;
CREATE INDEX ix_rent_partner ON rental_listings (partner_id, status);

CREATE TABLE rental_locations (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    rental_listing_id uuid         NOT NULL REFERENCES rental_listings (id) ON DELETE CASCADE,
    name              varchar(120) NOT NULL,
    address           varchar(250) NOT NULL,
    city              varchar(60)  NOT NULL,
    is_pickup         boolean      NOT NULL DEFAULT true,
    is_dropoff        boolean      NOT NULL DEFAULT true
);
CREATE INDEX ix_rent_loc_listing ON rental_locations (rental_listing_id);

-- Owner-defined unavailable periods. Cannot overlap each other.
CREATE TABLE rental_availability (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    rental_listing_id uuid        NOT NULL REFERENCES rental_listings (id) ON DELETE CASCADE,
    period            tstzrange   NOT NULL,
    reason            varchar(20) NOT NULL DEFAULT 'BLACKOUT',
    note              varchar(200),
    created_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_avail_reason CHECK (reason IN ('BLACKOUT', 'MAINTENANCE', 'OWNER_USE')),
    CONSTRAINT ck_avail_nonempty CHECK (NOT isempty(period)),
    CONSTRAINT ex_avail_no_overlap EXCLUDE USING gist (rental_listing_id WITH =, period WITH &&)
);

CREATE TABLE rental_bookings (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_ref        varchar(16)    NOT NULL UNIQUE,
    rental_listing_id  uuid           NOT NULL REFERENCES rental_listings (id),
    renter_id          uuid           NOT NULL REFERENCES users (id),
    pickup_location_id uuid           NOT NULL REFERENCES rental_locations (id),
    drop_location_id   uuid           NOT NULL REFERENCES rental_locations (id),
    start_at           timestamptz    NOT NULL,
    end_at             timestamptz    NOT NULL,
    period             tstzrange GENERATED ALWAYS AS (tstzrange(start_at, end_at, '[)')) STORED,
    status             varchar(20)    NOT NULL,
    hold_expires_at    timestamptz,
    base_amount        numeric(12, 2) NOT NULL,
    platform_fee       numeric(12, 2) NOT NULL,
    gst_amount         numeric(12, 2) NOT NULL,
    deposit_amount     numeric(12, 2) NOT NULL,
    total_amount       numeric(12, 2) NOT NULL,
    price_breakdown    jsonb,
    driver_name        varchar(100),
    driver_phone       varchar(13),
    licence_number_enc varchar(400),
    licence_doc_key    varchar(255),
    terms_accepted_at  timestamptz,
    approved_at        timestamptz,
    confirmed_at       timestamptz,
    cancelled_at       timestamptz,
    cancel_reason      varchar(300),
    refund_amount      numeric(12, 2),
    odometer_start     int,
    odometer_end       int,
    actual_return_at   timestamptz,
    version            bigint         NOT NULL DEFAULT 0,
    created_at         timestamptz    NOT NULL DEFAULT now(),
    updated_at         timestamptz    NOT NULL DEFAULT now(),
    CONSTRAINT ck_book_range CHECK (end_at > start_at),
    CONSTRAINT ck_book_status CHECK (status IN ('PENDING', 'PAYMENT_PENDING', 'CONFIRMED', 'ACTIVE', 'COMPLETED', 'CANCELLED', 'EXPIRED')),
    -- The database is the final arbiter of double booking. PENDING (awaiting host approval) does not reserve the car.
    CONSTRAINT ex_booking_no_overlap EXCLUDE USING gist (rental_listing_id WITH =, period WITH &&)
        WHERE (status IN ('PAYMENT_PENDING', 'CONFIRMED', 'ACTIVE'))
);
CREATE INDEX ix_book_renter ON rental_bookings (renter_id, status, start_at DESC);
CREATE INDEX ix_book_listing ON rental_bookings (rental_listing_id, status);
CREATE INDEX ix_book_hold_expiry ON rental_bookings (hold_expires_at) WHERE status = 'PAYMENT_PENDING';

CREATE TABLE payments (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id         uuid           NOT NULL REFERENCES rental_bookings (id),
    gateway            varchar(20)    NOT NULL,
    gateway_order_id   varchar(80)    NOT NULL UNIQUE,
    gateway_payment_id varchar(80) UNIQUE,
    amount             numeric(12, 2) NOT NULL,
    currency           varchar(3)     NOT NULL DEFAULT 'INR',
    status             varchar(12)    NOT NULL DEFAULT 'CREATED',
    failure_reason     varchar(300),
    verified_at        timestamptz,
    receipt_no         varchar(24) UNIQUE,
    created_at         timestamptz    NOT NULL DEFAULT now(),
    updated_at         timestamptz    NOT NULL DEFAULT now(),
    CONSTRAINT ck_pay_status CHECK (status IN ('CREATED', 'SUCCEEDED', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED')),
    CONSTRAINT ck_pay_gateway CHECK (gateway IN ('RAZORPAY', 'DEV_SIMULATED'))
);
CREATE INDEX ix_pay_booking ON payments (booking_id);

CREATE TABLE refunds (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id        uuid           NOT NULL REFERENCES payments (id),
    booking_id        uuid           NOT NULL REFERENCES rental_bookings (id),
    amount            numeric(12, 2) NOT NULL,
    reason            varchar(20)    NOT NULL,
    status            varchar(12)    NOT NULL DEFAULT 'REQUESTED',
    gateway_refund_id varchar(80) UNIQUE,
    created_at        timestamptz    NOT NULL DEFAULT now(),
    updated_at        timestamptz    NOT NULL DEFAULT now(),
    CONSTRAINT ck_refund_status CHECK (status IN ('REQUESTED', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT ck_refund_reason CHECK (reason IN ('CANCELLATION', 'EXPIRED_PAID', 'ADMIN', 'REJECTED'))
);
CREATE INDEX ix_refund_booking ON refunds (booking_id);
