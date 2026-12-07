-- AutoHive V1: identity, sessions, audit
CREATE EXTENSION IF NOT EXISTS btree_gist;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE users (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email             varchar(254) NOT NULL,
    phone             varchar(13)  NOT NULL,
    password_hash     varchar(100) NOT NULL,
    email_verified_at timestamptz,
    phone_verified_at timestamptz,
    status            varchar(20)  NOT NULL DEFAULT 'ACTIVE',
    last_login_at     timestamptz,
    deactivated_at    timestamptz,
    deleted_at        timestamptz,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    updated_at        timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_users_email_lower CHECK (email = lower(email)),
    CONSTRAINT ck_users_phone_fmt   CHECK (phone ~ '^\+91[6-9][0-9]{9}$'),
    CONSTRAINT ck_users_status      CHECK (status IN ('ACTIVE', 'DEACTIVATED', 'SUSPENDED'))
);
CREATE UNIQUE INDEX ux_users_email ON users (email) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX ux_users_phone ON users (phone) WHERE deleted_at IS NULL;

CREATE TABLE user_roles (
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role       varchar(20) NOT NULL,
    granted_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, role),
    CONSTRAINT ck_user_roles_role CHECK (role IN ('CUSTOMER', 'SELLER', 'DEALER', 'RENTAL_PARTNER', 'ADMIN'))
);

CREATE TABLE user_profiles (
    user_id       uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    full_name     varchar(100) NOT NULL,
    photo_key     varchar(255),
    city          varchar(80),
    date_of_birth date,
    business_name varchar(150),
    gstin         varchar(15),
    partner_status varchar(10) NOT NULL DEFAULT 'NONE',
    dealer_status  varchar(10) NOT NULL DEFAULT 'NONE',
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_profiles_partner_status CHECK (partner_status IN ('NONE', 'PENDING', 'VERIFIED', 'REJECTED')),
    CONSTRAINT ck_profiles_dealer_status  CHECK (dealer_status  IN ('NONE', 'PENDING', 'VERIFIED', 'REJECTED'))
);

CREATE TABLE refresh_tokens (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_id    uuid         NOT NULL,
    token_hash   varchar(64)  NOT NULL,
    expires_at   timestamptz  NOT NULL,
    revoked_at   timestamptz,
    replaced_by  uuid,
    ip           varchar(45),
    user_agent   varchar(255),
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_refresh_tokens_hash ON refresh_tokens (token_hash);
CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);
CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);

CREATE TABLE verification_tokens (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       varchar(20) NOT NULL,
    token_hash varchar(64) NOT NULL,
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ck_verification_type CHECK (type IN ('EMAIL', 'PASSWORD_RESET'))
);
CREATE UNIQUE INDEX ux_verification_tokens_hash ON verification_tokens (token_hash);
CREATE INDEX ix_verification_tokens_user_type ON verification_tokens (user_id, type);

CREATE TABLE audit_logs (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id    uuid,
    actor_roles varchar(100),
    action      varchar(80)  NOT NULL,
    entity_type varchar(60)  NOT NULL,
    entity_id   varchar(64),
    before_state jsonb,
    after_state  jsonb,
    ip          varchar(45),
    created_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX ix_audit_actor ON audit_logs (actor_id, created_at DESC);
