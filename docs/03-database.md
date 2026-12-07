# AutoHive: Database Design (PostgreSQL 16)

Extensions: `btree_gist`, `pg_trgm`, `citext`, `pgcrypto`.
Conventions: `id uuid PK default gen_random_uuid()`, `created_at/updated_at timestamptz`, soft delete via `deleted_at` where marked (SD). Enums as Postgres `text` with CHECK constraints (easier migrations than native enums). Flyway files `V1__...` onward.

## ER diagram

```mermaid
erDiagram
  users ||--o{ user_roles : has
  users ||--|| user_profiles : has
  users ||--o{ refresh_tokens : owns
  users ||--o{ vehicles : owns
  vehicle_brands ||--o{ vehicle_models : has
  vehicle_models ||--o{ vehicle_variants : has
  vehicle_variants ||--o{ vehicles : describes
  vehicles ||--o{ vehicle_images : has
  vehicles ||--o{ vehicle_documents : has
  vehicles ||--o| sale_listings : "sold via"
  vehicles ||--o| rental_listings : "rented via"
  users ||--o{ favourites : saves
  sale_listings ||--o{ favourites : in
  sale_listings ||--o{ seller_enquiries : receives
  sale_listings ||--o{ test_drive_requests : receives
  rental_listings ||--o{ rental_availability : blocks
  rental_listings ||--o{ rental_bookings : booked
  users ||--o{ rental_bookings : makes
  rental_bookings ||--o{ payments : paid_by
  payments ||--o{ refunds : has
  rental_bookings ||--o| deposit_ledger : tracks
  vehicles ||--o{ inspections : inspected
  inspections ||--o{ inspection_reports : contains
  inspection_criteria ||--o{ inspection_reports : scored_by
  users ||--o{ reviews : writes
  users ||--o{ notifications : receives
  users ||--o{ saved_searches : saves
  users ||--o{ user_search_history : logs
  users ||--o{ audit_logs : acts
```

## Tables

### Identity
- **users**(SD): id, email varchar(254) stored lower-case (CHECK), unique among non-deleted, phone varchar(15) UNIQUE (E.164, +91), password_hash, email_verified_at, phone_verified_at, status `ACTIVE|DEACTIVATED|SUSPENDED`, last_login_at.
- **user_roles**: user_id FK, role `CUSTOMER|SELLER|DEALER|RENTAL_PARTNER|ADMIN`, granted_by, granted_at; PK(user_id, role).
- **user_profiles**: user_id PK/FK, full_name, photo_key, city, dob, business_name (dealer/partner), gstin, partner_status `NONE|PENDING|VERIFIED|REJECTED`, dealer_status same.
- **refresh_tokens**: id, user_id FK, family_id, token_hash UNIQUE, expires_at, revoked_at, replaced_by, ip, user_agent.
- **verification_tokens**: id, user_id, type `EMAIL|PASSWORD_RESET`, token_hash UNIQUE, expires_at, used_at. (OTPs live in Redis.)

### Catalogue
- **vehicle_brands**: id, name UNIQUE, slug UNIQUE, logo_key. **vehicle_models**: brand_id FK, name, body_type, UNIQUE(brand_id,name). **vehicle_variants**: model_id FK, name, fuel_type, transmission, engine_cc, mileage_kmpl, seats, safety_features jsonb, features jsonb, UNIQUE(model_id,name,fuel_type,transmission).
- **vehicles**(SD): id, owner_id FK users, variant_id FK, registration_number (normalised, UNIQUE where not deleted), manufacture_year, registration_year, registration_city, km_driven, owners_count, owners_count_source `VERIFIED|SELLER_PROVIDED`, colour, condition_notes, is_demo.
- **vehicle_images**: id, vehicle_id FK, storage_key, position, kind `EXTERIOR|INTERIOR|OTHER`, is_cover; UNIQUE(vehicle_id, position).
- **vehicle_documents**: id, vehicle_id FK, type `RC|INSURANCE|PUC|SERVICE_HISTORY|OWNERSHIP_AUTH|OTHER`, storage_key (private bucket), status `UPLOADED|VERIFIED|REJECTED`, verified_by, verified_at, expires_on, reject_reason.
- **vehicle_trust_facts**: vehicle_id, fact_key (`REGISTRATION`,`INSURANCE`,`PUC`,`SERVICE_HISTORY`,`ACCIDENT_DISCLOSURE`,`OWNER_COUNT`,`SELLER_IDENTITY`), provenance `VERIFIED|SELLER_PROVIDED|UNAVAILABLE`, value jsonb, verified_by, verified_at; PK(vehicle_id, fact_key). Missing row = UNAVAILABLE. A CHECK requires verified_by when provenance = VERIFIED.

### Listings
- **sale_listings**(SD): id, vehicle_id FK UNIQUE (one active per vehicle), seller_id FK, title, description, asking_price, city, locality, lat, lng, status (see state machine), reject_reason, reviewed_by, published_at, view_count, searchable_text tsvector (generated), is_demo. Indexes: (status, city, asking_price), (status, published_at DESC), GIN(searchable_text), GIN trigram on title.
- **seller_enquiries**: id, listing_id FK, buyer_id FK, message, preferred_contact, status `NEW|RESPONDED|CLOSED`, reply, replied_at, kind `ENQUIRY|CALLBACK`.
- **test_drive_requests**: id, listing_id, buyer_id, preferred_at, status `REQUESTED|ACCEPTED|DECLINED|COMPLETED|CANCELLED`, note.
- **favourites**: user_id, listing_id, created_at, PK(user_id, listing_id). Also `price_at_save` for price-drop alerts.
- **listing_views_daily**: listing_id, day, views; PK(listing_id, day). (Buffered via Redis counter.)
- **listing_reports**: id, listing_id, reporter_id, reason, details, status `OPEN|ACTION_TAKEN|DISMISSED`.

### Rentals
- **rental_listings**(SD): id, vehicle_id FK UNIQUE, partner_id FK users, hourly_price NULL, daily_price, weekly_discount_pct, security_deposit, km_allowance_per_day, excess_km_rate, fuel_policy, category, seats, min_duration_hours, max_duration_days, min_notice_hours, booking_mode `INSTANT|APPROVAL`, cancellation_policy jsonb (tiers: hours_before → refund_pct), insurance_info, pickup_instructions, status `DRAFT|PENDING_VERIFICATION|ACTIVE|PAUSED|REJECTED`, is_demo.
- **rental_locations**: id, rental_listing_id FK, city, address, lat, lng, is_pickup, is_dropoff.
- **rental_availability**: id, rental_listing_id FK, period tstzrange, reason `BLACKOUT|MAINTENANCE|OWNER_USE`; EXCLUDE gist on (rental_listing_id =, period &&).
- **rental_bookings**: id, booking_ref UNIQUE, rental_listing_id FK, renter_id FK, pickup_location_id, drop_location_id, start_at, end_at, **period tstzrange GENERATED ALWAYS AS (tstzrange(start_at,end_at,'[)')) STORED**, status, hold_expires_at, price_breakdown jsonb (base, deposit, gst, fee, total), total_amount, deposit_amount, driver_name, driver_phone, licence_number_enc (app-level AES-GCM), licence_document_key (private), terms_accepted_at, approved_by_partner_at, cancelled_at, cancel_reason, odometer_start/end, actual_return_at, version bigint (@Version).
  CHECK(end_at > start_at). **EXCLUDE USING gist (rental_listing_id WITH =, period WITH &&) WHERE (status IN ('PAYMENT_PENDING','CONFIRMED','ACTIVE'))**.
  Indexes: (renter_id, status), (rental_listing_id, status), partial (hold_expires_at) WHERE status='PAYMENT_PENDING'.
  Note: PENDING (approval awaiting) does not block; approval promotes to PAYMENT_PENDING, where the constraint is enforced.
- **booking_extensions**: id, booking_id, requested_end_at, status `REQUESTED|APPROVED|REJECTED|EXPIRED`, extra_amount.

### Payments
- **payments**: id, booking_id FK, gateway `RAZORPAY|DEV_SIMULATED`, gateway_order_id UNIQUE, gateway_payment_id UNIQUE NULL, amount, currency, status `CREATED|PENDING|SUCCEEDED|FAILED|REFUNDED|PARTIALLY_REFUNDED`, failure_reason, verified_at, receipt_no UNIQUE, idempotency_key UNIQUE.
- **payment_events**: id, gateway_event_id UNIQUE, payment_id NULL, type, payload jsonb, processed_at. (Webhook idempotency and audit.)
- **refunds**: id, payment_id FK, booking_id, amount, reason `CANCELLATION|ADMIN|EXPIRED_PAID|DEPOSIT_RELEASE`, status `REQUESTED|PROCESSING|SUCCEEDED|FAILED`, gateway_refund_id UNIQUE NULL, initiated_by.
- **deposit_ledger**: id, booking_id, entry `HELD|RELEASED|DEDUCTED`, amount, note, created_at.

### Inspections
- **inspection_criteria**: id, code UNIQUE, name, category, weight numeric, max_score, active.
- **inspections**: id, vehicle_id FK, inspector_id FK users, status `SCHEDULED|COMPLETED|CANCELLED`, overall_score numeric NULL, summary, completed_at, is_demo.
- **inspection_reports**: id, inspection_id FK, criterion_id FK, score, remarks, photo_key; UNIQUE(inspection_id, criterion_id). Overall score = Σ(score/max·weight)/Σweight × 100, computed in service on completion.

### Engagement and ops
- **reviews**(SD): id, author_id, target_type `VEHICLE|SELLER|RENTAL_PARTNER|RENTAL_BOOKING`, target_id, booking_id NULL UNIQUE per author+booking, rating 1..5 CHECK, title, body, status `PUBLISHED|HIDDEN|FLAGGED`. Verified-renter flag derived from booking_id.
- **rating_aggregates**: target_type, target_id, avg, count; PK both (maintained by consumer).
- **notifications**: id, user_id, type, title, body, payload jsonb, read_at, channel `IN_APP|EMAIL`, delivery_status.
- **saved_searches**: id, user_id, name, criteria jsonb, alert_enabled, last_alerted_at.
- **user_search_history**: id, user_id, query, criteria jsonb, created_at (capped per user by job).
- **recently_viewed**: user_id, listing_id, viewed_at; PK(user_id, listing_id).
- **complaints**: id, user_id, booking_id NULL, subject, body, status.
- **outbox_events**: id, aggregate_type, aggregate_id, event_type, payload jsonb, created_at, published_at NULL.
- **audit_logs**: id, actor_id, actor_role, action, entity_type, entity_id, before jsonb, after jsonb, ip, created_at. Append-only (no UPDATE/DELETE grants for the app role).
- **price_model_coefficients**: key, scope, value; configurable estimator inputs.

## Key query indexes
- Buy search: partial index on `sale_listings (city, asking_price) WHERE status='ACTIVE' AND deleted_at IS NULL`; on `vehicles (manufacture_year, km_driven)`; on `vehicle_variants (fuel_type, transmission)`.
- Rental availability search: `NOT EXISTS` against bookings with `period && tstzrange(:from,:to)` and against `rental_availability`, served by the gist indexes created for the exclusion constraints.
