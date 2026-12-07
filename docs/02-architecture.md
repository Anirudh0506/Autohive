# AutoHive: System Architecture

## 1. Context

```
Browser (React SPA) ──HTTPS──> Spring Boot modular monolith ──> PostgreSQL
        │  └─WebSocket(STOMP)──┘        │    │    │
        │                               │    │    └─> Redis (cache, rate limit, OTP, STOMP relay optional)
        └──S3 presigned PUT/GET──> S3   │    └──────> Kafka (domain events)
                                        └──> Razorpay (orders, webhooks), AiProvider, Email/SMS adapters
```

## 2. Module boundaries (backend, `com.autohive`)

Each module: `api` (controllers + DTOs), `domain` (entities, enums), `service`, `repo`, `mapper`. Other modules call only a module's `service` interface, never its repositories. Enforced with an ArchUnit test.

| Module | Owns |
|---|---|
| auth | login, tokens, OTP, verification, password reset |
| users | users, roles, profiles, deactivation |
| vehicles | vehicle master (brand/model/variant), vehicle, images, documents, trust profile |
| listings | sale listings, moderation state machine, enquiries, test drives, favourites |
| rentals | rental listings, availability, pricing/quote |
| bookings | holds, bookings, state machine, extensions, expiry job |
| payments | gateway abstraction, payments, refunds, deposits, webhooks, receipts |
| inspections | criteria, inspections, reports, score |
| notifications | in-app, email, Kafka consumers, WebSocket push |
| reviews | reviews, ratings aggregates, moderation |
| search | query building, saved searches, history, `SearchService` interface |
| recommendations | scoring, AI provider, price estimator, conversational parser |
| admin | admin-only orchestration endpoints, analytics, audit view |
| common | `ApiResponse`, exceptions, audit, security utils, storage (S3), clock |
| config | security, CORS, Redis, Kafka, OpenAPI, properties |

## 3. Key design decisions

**D1. Overlap prevention (the critical rule).**
`rental_bookings` has `period tstzrange` and
`EXCLUDE USING gist (rental_listing_id WITH =, period WITH &&) WHERE (status IN ('PAYMENT_PENDING','CONFIRMED','ACTIVE'))`
(requires `btree_gist`). Holds are rows in the same constraint domain: a hold is a booking in `PAYMENT_PENDING` with `hold_expires_at`. Creating a hold:
1. `@Transactional`, `SELECT ... FOR UPDATE` on the `rental_listings` row (serialises per vehicle, also validates blackout/min notice/duration).
2. Check `rental_availability` blackouts.
3. Insert booking. If the exclusion constraint fires, map `SQLState 23P01` to `409 VEHICLE_UNAVAILABLE`.
4. Scheduled job (every 30 s, `FOR UPDATE SKIP LOCKED`) marks expired holds `EXPIRED`, freeing the range. Search queries also ignore holds past `hold_expires_at`, so correctness never depends on the job's timing. Because the constraint ignores time, expired-but-unswept rows are swept inside the hold transaction before insert.
Database is the final arbiter; the UI check is advisory only.

**D2. Payment trust.** Frontend callback only triggers `POST /payments/{id}/verify`, which re-checks the HMAC signature and fetches the order status from Razorpay server-side. The webhook (`/webhooks/razorpay`, raw body signature check, idempotent via `payment_events.event_id` unique) is authoritative. Booking moves to CONFIRMED only in the payments service, in one transaction with the payment status change. A late success on an expired hold: if range still free, re-acquire and confirm; otherwise auto-refund and notify.

**D3. Events.** Transactional outbox table `outbox_events` written in the same transaction as the state change; a relay publishes to Kafka topics (`booking.events`, `payment.events`, `listing.events`, `review.events`). Consumers (notifications, search alerts, rating aggregates) are idempotent via processed-event ids. Local dev without Kafka is not supported; compose provides it (single-node KRaft).

**D4. Auth.** Access JWT (15 min, HS256 locally, key from env; RS256-ready) with `sub`, `roles`. Refresh tokens: opaque random, stored hashed with `family_id`; rotated on use; reuse of a rotated token revokes the family. Frontend keeps the access token in memory and the refresh token in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth`. CSRF risk is limited to the refresh endpoint and covered by SameSite plus an origin check.

**D5. Authorization.** Method security (`@PreAuthorize`) for role gates, plus explicit ownership checks in services (`assertOwner`). Admin routes under `/api/v1/admin/**` require ROLE_ADMIN. A negative-permission test exists per resource type.

**D6. Files.** Browser uploads directly to S3 via presigned PUT after backend validates declared content type and size (images ≤ 8 MB, docs ≤ 10 MB; magic-byte check on finalise). Public images in one bucket (CDN-ready); documents (RC, insurance, licence, ID) in a private bucket served only via 2-minute presigned GET after an authorization check, each access audit-logged. S3Mock locally (MinIO stopped publishing community images, so it was replaced; S3Mock does not enforce auth or policies).

**D7. Search.** `SearchService` interface returning `Page<ListingSummary>` from a `SearchCriteria` object. v1 impl: JPA Specifications/QueryDSL-free native SQL with composite and partial indexes, `pg_trgm` GIN on `searchable_text` and `tsvector`. A later `OpenSearchSearchService` swaps in via config. Pagination is offset-based now, with keyset option noted for deep paging.

**D8. Caching and limits (Redis).** Cached: brand/model catalogue, listing detail (60 s, evicted on update), recommendations per user (5 min). Rate limit (token bucket): auth 10/min/IP, OTP 3/10min/phone, search 120/min/IP. OTPs stored hashed with 5-min TTL and attempt counter.

**D9. AI.** `AiProvider.extractFilters(text)` with implementations `RuleBasedProvider` (default, deterministic) and `LlmProvider` (HTTP, env-configured). A circuit breaker falls back to rule-based. LLM output is parsed into the typed `SearchFilters` and validated; it never builds SQL. Price estimator is pure Java using DB-configured coefficients.

**D10. Realtime.** STOMP over WebSocket for `/user/queue/notifications` and `/user/queue/bookings/{id}` only. Authenticated by access token on CONNECT.

**D11. Money.** `NUMERIC(12,2)` in DB, `BigDecimal` in Java, paise `long` for gateway. Currency fixed INR. All times stored UTC (`timestamptz`), presented in Asia/Kolkata.

**D12. Demo data.** Flyway repeatable migration under profile `dev`/`demo` only; every demo row `is_demo = true`; UI shows a "Demo data" tag.

## 4. State machines

Sale listing: `DRAFT → PENDING_REVIEW → ACTIVE ⇄ PAUSED`, `PENDING_REVIEW → REJECTED → DRAFT`, `ACTIVE → SOLD | EXPIRED | REMOVED`.

Rental booking:
```
PENDING (awaiting partner approval, approval mode only)
   ├─approve→ PAYMENT_PENDING (hold) ─paid→ CONFIRMED ─pickup→ ACTIVE ─return→ COMPLETED
   │                   └─timeout→ EXPIRED
   └─reject/cancel→ CANCELLED
CONFIRMED ─cancel→ CANCELLED (refund per policy)
```
Instant-book listings skip PENDING. Transitions live in a single `BookingStateMachine` class with an allowed-transition table; illegal transitions throw `409`.

## 5. Cross-cutting

- Response envelope: `{ "success": true, "data": ..., "meta": {page...} }`; errors `{ "success": false, "error": { "code", "message", "details[]", "traceId" } }` (RFC 7807-compatible fields can be added).
- Validation: Bean Validation on DTOs, domain checks in services.
- Audit: `AuditService.record(actor, action, entityType, entityId, diff)` called by admin and sensitive flows.
- Soft delete: `deleted_at` on users, vehicles, listings, reviews; Hibernate `@SQLRestriction`.
- Config: `application.yml` + `-dev`, `-test`, `-prod`; all secrets via env.

## 6. Deployment topology

Local: `docker compose` → postgres, redis, kafka, minio, backend, frontend (nginx), mailpit (dev email sink).
AWS target: ECS Fargate (backend, frontend static on S3 + CloudFront), RDS Postgres, ElastiCache Redis, MSK, S3, Secrets Manager, ALB. CI/CD: GitHub Actions (backend test+build, frontend lint+test+build, image push, deploy stub).

## 7. Repository layout

```
Autohive/
  backend/        (Maven, com.autohive.*)
  frontend/       (Vite + React + TS)
  infra/          (docker, compose, nginx, env templates)
  docs/
  .github/workflows/
```
