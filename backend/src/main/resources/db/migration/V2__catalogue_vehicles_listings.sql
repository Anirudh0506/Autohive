-- AutoHive V2: vehicle catalogue, vehicles, photos, trust facts, sale listings, favourites, enquiries, test drives

ALTER TABLE users ADD COLUMN is_demo boolean NOT NULL DEFAULT false;

CREATE TABLE vehicle_brands (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name          varchar(60) NOT NULL UNIQUE,
    slug          varchar(60) NOT NULL UNIQUE,
    popular       boolean     NOT NULL DEFAULT false,
    display_order int         NOT NULL DEFAULT 100
);

CREATE TABLE vehicle_models (
    id        uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    brand_id  uuid        NOT NULL REFERENCES vehicle_brands (id),
    name      varchar(80) NOT NULL,
    slug      varchar(80) NOT NULL,
    body_type varchar(20) NOT NULL,
    UNIQUE (brand_id, slug),
    CONSTRAINT ck_models_body CHECK (body_type IN ('HATCHBACK', 'SEDAN', 'SUV', 'MUV', 'COUPE', 'CONVERTIBLE', 'PICKUP'))
);
CREATE INDEX ix_models_slug ON vehicle_models (slug);

CREATE TABLE vehicle_variants (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    model_id        uuid        NOT NULL REFERENCES vehicle_models (id),
    name            varchar(80) NOT NULL,
    fuel_type       varchar(10) NOT NULL,
    transmission    varchar(10) NOT NULL,
    engine_cc       int,
    mileage_kmpl    numeric(4, 1),
    power_ps        int,
    seats           smallint    NOT NULL DEFAULT 5,
    safety_features jsonb       NOT NULL DEFAULT '[]',
    features        jsonb       NOT NULL DEFAULT '[]',
    UNIQUE (model_id, name),
    CONSTRAINT ck_variants_fuel CHECK (fuel_type IN ('PETROL', 'DIESEL', 'CNG', 'ELECTRIC', 'HYBRID')),
    CONSTRAINT ck_variants_trans CHECK (transmission IN ('MANUAL', 'AUTOMATIC'))
);

CREATE TABLE vehicles (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id            uuid        NOT NULL REFERENCES users (id),
    variant_id          uuid        NOT NULL REFERENCES vehicle_variants (id),
    registration_number varchar(12),
    registration_rto    varchar(6),
    manufacture_year    int         NOT NULL,
    registration_year   int         NOT NULL,
    km_driven           int         NOT NULL,
    owners_count        int         NOT NULL DEFAULT 1,
    colour              varchar(40),
    condition_notes     text,
    is_demo             boolean     NOT NULL DEFAULT false,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    deleted_at          timestamptz,
    CONSTRAINT ck_vehicles_km CHECK (km_driven >= 0),
    CONSTRAINT ck_vehicles_years CHECK (manufacture_year BETWEEN 1990 AND 2100 AND registration_year >= manufacture_year),
    CONSTRAINT ck_vehicles_owners CHECK (owners_count BETWEEN 1 AND 9)
);
CREATE UNIQUE INDEX ux_vehicles_registration ON vehicles (registration_number)
    WHERE deleted_at IS NULL AND registration_number IS NOT NULL;
CREATE INDEX ix_vehicles_owner ON vehicles (owner_id);
CREATE INDEX ix_vehicles_variant ON vehicles (variant_id);
CREATE INDEX ix_vehicles_year_km ON vehicles (manufacture_year, km_driven);

-- Photos: either an uploaded object (storage_key) or an externally hosted, attributed image (demo content).
CREATE TABLE vehicle_images (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id     uuid         NOT NULL REFERENCES vehicles (id) ON DELETE CASCADE,
    storage_key    varchar(255),
    url            varchar(700) NOT NULL,
    thumb_url      varchar(700) NOT NULL,
    kind           varchar(10)  NOT NULL DEFAULT 'EXTERIOR',
    position       int          NOT NULL,
    is_cover       boolean      NOT NULL DEFAULT false,
    representative boolean      NOT NULL DEFAULT false,
    author         varchar(200),
    license        varchar(60),
    license_url    varchar(300),
    source_url     varchar(500),
    created_at     timestamptz  NOT NULL DEFAULT now(),
    UNIQUE (vehicle_id, position) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT ck_images_kind CHECK (kind IN ('EXTERIOR', 'INTERIOR', 'OTHER'))
);

-- Private documents (RC, insurance, ...). Stored in the PRIVATE bucket and never exposed publicly.
CREATE TABLE vehicle_documents (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id    uuid         NOT NULL REFERENCES vehicles (id) ON DELETE CASCADE,
    type          varchar(20)  NOT NULL,
    storage_key   varchar(255) NOT NULL,
    status        varchar(10)  NOT NULL DEFAULT 'UPLOADED',
    verified_by   uuid REFERENCES users (id),
    verified_at   timestamptz,
    reject_reason varchar(300),
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_docs_type CHECK (type IN ('RC', 'INSURANCE', 'PUC', 'SERVICE_HISTORY', 'OWNERSHIP_AUTH', 'OTHER')),
    CONSTRAINT ck_docs_status CHECK (status IN ('UPLOADED', 'VERIFIED', 'REJECTED'))
);
CREATE INDEX ix_docs_vehicle ON vehicle_documents (vehicle_id);

-- A row exists only when something is known. A missing fact is "unavailable". VERIFIED needs a named verifier.
CREATE TABLE vehicle_trust_facts (
    vehicle_id  uuid        NOT NULL REFERENCES vehicles (id) ON DELETE CASCADE,
    fact_key    varchar(30) NOT NULL,
    provenance  varchar(20) NOT NULL,
    value       text        NOT NULL,
    verified_by uuid REFERENCES users (id),
    verified_at timestamptz,
    PRIMARY KEY (vehicle_id, fact_key),
    CONSTRAINT ck_facts_key CHECK (fact_key IN ('REGISTRATION', 'OWNER_COUNT', 'ACCIDENT_DISCLOSURE', 'INSURANCE', 'PUC',
                                                'SERVICE_HISTORY', 'SELLER_IDENTITY')),
    CONSTRAINT ck_facts_prov CHECK (provenance IN ('VERIFIED', 'SELLER_PROVIDED')),
    CONSTRAINT ck_facts_verified_by CHECK (provenance <> 'VERIFIED' OR (verified_by IS NOT NULL AND verified_at IS NOT NULL))
);

CREATE TABLE sale_listings (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id    uuid          NOT NULL UNIQUE REFERENCES vehicles (id),
    seller_id     uuid          NOT NULL REFERENCES users (id),
    title         varchar(160)  NOT NULL,
    description   text,
    asking_price  numeric(12, 2) NOT NULL,
    city          varchar(60)   NOT NULL,
    locality      varchar(80),
    status        varchar(20)   NOT NULL DEFAULT 'DRAFT',
    reject_reason varchar(500),
    reviewed_by   uuid REFERENCES users (id),
    reviewed_at   timestamptz,
    published_at  timestamptz,
    view_count    int           NOT NULL DEFAULT 0,
    featured      boolean       NOT NULL DEFAULT false,
    is_demo       boolean       NOT NULL DEFAULT false,
    created_at    timestamptz   NOT NULL DEFAULT now(),
    updated_at    timestamptz   NOT NULL DEFAULT now(),
    deleted_at    timestamptz,
    CONSTRAINT ck_sale_price CHECK (asking_price > 0),
    CONSTRAINT ck_sale_status CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'ACTIVE', 'PAUSED', 'REJECTED', 'SOLD', 'REMOVED'))
);
CREATE INDEX ix_sale_active_city_price ON sale_listings (city, asking_price) WHERE status = 'ACTIVE' AND deleted_at IS NULL;
CREATE INDEX ix_sale_active_published ON sale_listings (published_at DESC) WHERE status = 'ACTIVE' AND deleted_at IS NULL;
CREATE INDEX ix_sale_seller ON sale_listings (seller_id, status);
CREATE INDEX ix_sale_review_queue ON sale_listings (created_at) WHERE status = 'PENDING_REVIEW';
CREATE INDEX ix_sale_title_trgm ON sale_listings USING gin (title gin_trgm_ops);

CREATE TABLE favourites (
    user_id        uuid          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    listing_id     uuid          NOT NULL REFERENCES sale_listings (id) ON DELETE CASCADE,
    price_at_save  numeric(12, 2) NOT NULL,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, listing_id)
);

CREATE TABLE seller_enquiries (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id    uuid        NOT NULL REFERENCES sale_listings (id) ON DELETE CASCADE,
    buyer_id      uuid        NOT NULL REFERENCES users (id),
    kind          varchar(10) NOT NULL DEFAULT 'ENQUIRY',
    message       text,
    contact_phone varchar(13) NOT NULL,
    status        varchar(10) NOT NULL DEFAULT 'NEW',
    reply         text,
    replied_at    timestamptz,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_enq_kind CHECK (kind IN ('ENQUIRY', 'CALLBACK')),
    CONSTRAINT ck_enq_status CHECK (status IN ('NEW', 'RESPONDED', 'CLOSED'))
);
CREATE INDEX ix_enq_listing ON seller_enquiries (listing_id, created_at DESC);
CREATE INDEX ix_enq_buyer ON seller_enquiries (buyer_id, created_at DESC);

CREATE TABLE test_drive_requests (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id   uuid        NOT NULL REFERENCES sale_listings (id) ON DELETE CASCADE,
    buyer_id     uuid        NOT NULL REFERENCES users (id),
    preferred_at timestamptz NOT NULL,
    note         varchar(500),
    status       varchar(12) NOT NULL DEFAULT 'REQUESTED',
    seller_note  varchar(500),
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_td_status CHECK (status IN ('REQUESTED', 'ACCEPTED', 'DECLINED', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX ix_td_listing ON test_drive_requests (listing_id, preferred_at);
CREATE INDEX ix_td_buyer ON test_drive_requests (buyer_id, preferred_at DESC);

-- Editorial images (home hero) with attribution, served through the API so the frontend never hardcodes URLs.
CREATE TABLE site_media (
    media_key   varchar(40) PRIMARY KEY,
    url         varchar(700) NOT NULL,
    thumb_url   varchar(700) NOT NULL,
    author      varchar(200),
    license     varchar(60),
    license_url varchar(300),
    source_url  varchar(500),
    alt         varchar(200)
);
