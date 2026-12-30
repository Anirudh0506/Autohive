# AutoHive HLD and interview guide

Built from the README, `docs/02-architecture.md`, `docs/07-deployment.md`, `pom.xml`, `application.yml`, the Flyway migrations and the controller mappings. Where the planned design and the built code differ, this document describes the built code and says so.

## 1. One-minute pitch

AutoHive is an automotive marketplace for India. One account can buy pre-owned cars, sell a car, and rent self-drive cars. It is a React SPA talking to a Spring Boot modular monolith backed by PostgreSQL, with Redis for rate limits and OTPs and S3-compatible storage for photos and documents. Money is computed server-side, and double bookings are prevented in the database.

## 2. Requirements

**Functional**
- Auth: register, login (email or mobile), OTP login, email verification, password reset, refresh-token rotation.
- Roles: CUSTOMER, SELLER, DEALER, RENTAL_PARTNER, ADMIN. Dealer and partner roles need admin approval.
- Buy: catalogue, filtered search, car page with Trust Profile, wishlist, compare (max 3), enquiries, test-drive requests.
- Sell: 8-step listing wizard with photo upload, seller dashboard, admin moderation (approve or reject with a reason).
- Rent: availability-aware search, server-computed quote, 10-minute hold, payment, driver and licence details, cancellation with tiered refunds, partner dashboard (cars, blackout dates, approve or reject, handover, return).
- In-app notifications, reviews (only the renter of a COMPLETED booking, once), seller price hint, recommendations, admin overview.

**Non-functional**

| Concern | Target |
|---|---|
| Correctness | No double bookings under concurrency. Client never sends money amounts. |
| Security | Short-lived JWT, rotating refresh token, encrypted licence numbers, private bucket, audit log. |
| Consistency | Strong consistency for bookings and payments (single PostgreSQL, ACID). |
| Scale | Modest. Stateless backend instances behind a load balancer. |
| Operability | Flyway migrations, health endpoint, CI, containers. |

## 3. The whole HLD diagram

```
                                  ┌─────────────────────────────────┐
                                  │            USERS                │
                                  │ Customer · Seller · Dealer      │
                                  │ Rental Partner · Admin          │
                                  └───────────────┬─────────────────┘
                                                  │ HTTPS
                                  ┌───────────────▼─────────────────┐
                                  │  nginx (frontend container)     │
                                  │  - serves React SPA             │
                                  │  - proxies /api → backend       │
                                  │    (same origin, so SameSite    │
                                  │    =Strict cookie works)        │
                                  └───────────────┬─────────────────┘
                                                  │ JSON, Bearer JWT (15 min)
                                                  │ + HttpOnly refresh cookie
┌──────────────────────────────────────────────────▼───────────────────────────────────────────┐
│                         SPRING BOOT MODULAR MONOLITH (stateless, 1..N instances)            │
│                                                                                              │
│  Security filter chain: JWT validation → role check → rate limit → request id → controllers  │
│                                                                                              │
│  ┌────────┐ ┌───────┐ ┌──────────┐ ┌──────────┐ ┌─────────┐ ┌──────────┐ ┌──────────────┐   │
│  │ auth   │ │ users │ │ vehicles │ │ listings │ │ rentals │ │ bookings │ │ payments     │   │
│  │ JWT    │ │ roles │ │ catalogue│ │ sale,    │ │ pricing │ │ holds,   │ │ gateway port │   │
│  │ refresh│ │profile│ │ images,  │ │ moderate,│ │ blackout│ │ lifecycle│ │ refunds,     │   │
│  │ OTP    │ │       │ │ trust    │ │ enquiry  │ │ quote   │ │ expiry   │ │ webhook      │   │
│  └────────┘ └───────┘ └──────────┘ └──────────┘ └─────────┘ └──────────┘ └──────────────┘   │
│  ┌───────────────┐ ┌─────────┐ ┌──────────┐ ┌───────┐ ┌──────────────────────────────────┐  │
│  │ notifications │ │ reviews │ │ insights │ │ admin │ │ common: errors, audit, storage,  │  │
│  │ (in-app)      │ │ rating  │ │ price    │ │ stats │ │ mail, sms, rate limit, crypto    │  │
│  │               │ │ average │ │ hint,recs│ │       │ │                                  │  │
│  └───────────────┘ └─────────┘ └──────────┘ └───────┘ └──────────────────────────────────┘  │
│                                                                                              │
│  Scheduled job: expire unpaid holds (cleanup only, correctness does not depend on it)        │
└───────┬───────────────┬────────────────────┬─────────────────────┬───────────────────────────┘
        │               │                    │                     │
        ▼               ▼                    ▼                     ▼
┌───────────────┐ ┌────────────┐   ┌──────────────────┐   ┌──────────────────────┐
│ PostgreSQL 16 │ │ Redis      │   │ S3-compatible    │   │ External services    │
│ system of     │ │ OTP store, │   │ public bucket:   │   │ Razorpay (orders,    │
│ record        │ │ rate limit │   │  listing images  │   │  verify, webhook)    │
│ Flyway V1-V6  │ │            │   │ private bucket:  │   │ SMTP/SES (email)     │
│ gist EXCLUDE  │ │            │   │  licences, RC    │   │ SMS provider (NOT    │
│ constraints   │ │            │   │ (presigned URLs) │   │  built yet)          │
└───────────────┘ └────────────┘   └────────▲─────────┘   └──────────┬───────────┘
                                            │                        │
                          Browser uploads/downloads directly         │
                          using presigned PUT/GET URLs               │
                                                                     │
                      Razorpay ── signed webhook ───────────────────►┘ (POST /payments/webhook/razorpay)
```

**30-second explanation:** The browser talks only to nginx. nginx serves the React app and forwards `/api` to one Spring Boot application. That application is split into modules with clear responsibilities, but it deploys as one unit. PostgreSQL holds all business data, Redis holds short-lived data (OTPs, rate counters), and S3 holds files. The browser uploads files straight to S3 with presigned URLs, and Razorpay calls back through a signed webhook.

## 4. Tech stack and why

| Layer | Choice | Reason |
|---|---|---|
| Backend | Java 21, Spring Boot 3.4 | Mature ecosystem, strong transaction and security support. |
| Style | Modular monolith | One deploy, one transaction boundary for booking plus payment, clear module seams for later extraction. |
| DB | PostgreSQL 16 | Exclusion constraints (`btree_gist`, `tstzrange`) give database-level overlap protection. |
| Migrations | Flyway V1 to V6, demo data in `db/demo` | Versioned, forward-only. `ddl-auto: validate` stops schema drift. |
| Cache and limits | Redis | OTP with TTL and attempt counter, rate limiting. |
| Storage | S3 API (S3Mock locally) | Browser uploads directly via presigned URL. |
| Frontend | React 18, TypeScript, Vite, Tailwind 4, React Router, TanStack Query, Zustand, React Hook Form, Zod | Server state in TanStack Query, small client state in Zustand, validation with Zod. |
| Tests | JUnit with real PostgreSQL, React Testing Library with MSW | Integration tests hit real DB constraints. |
| CI | GitHub Actions | Backend verify, frontend typecheck, test and build, image builds. |

## 5. Backend module map (`com.autohive`)

| Module | Responsibility |
|---|---|
| auth | Login, access JWT, refresh rotation, OTP, verification and reset tokens |
| users | Users, roles, profile, deactivation, role applications |
| vehicles | Brand, model, variant catalogue, vehicles, images, documents, trust facts |
| listings | Sale listings, moderation states, enquiries, test drives, favourites |
| rentals | Rental listings, locations, blackout dates, pricing and quote |
| bookings | Booking lifecycle, holds, expiry job, licence upload, receipts |
| payments | `PaymentGateway` port (Dev and Razorpay adapters), payments, refunds, webhook |
| notifications | In-app notifications, written in the same transaction as the change |
| reviews | Reviews and rating aggregate on the listing |
| insights | Price hint (percentile of comparables), recommendations (rule-scored from saved cars) |
| admin | Overview metrics |
| common, config | Error envelope, audit, rate limit, storage, mail, SMS, security config, business-rule properties |

Layering inside each module: `api` (controllers), `dto`, `service`, `domain` (entities), `repo`.

## 6. Data model

| Group | Tables |
|---|---|
| Identity | users, user_roles, user_profiles, refresh_tokens, verification_tokens, audit_logs |
| Catalogue | vehicle_brands, vehicle_models, vehicle_variants, vehicles, vehicle_images, vehicle_documents, vehicle_trust_facts |
| Sale | sale_listings, favourites, seller_enquiries, test_drive_requests, site_media |
| Rental | rental_listings, rental_locations, rental_availability, rental_bookings, payments, refunds, webhook_events |
| Engagement | notifications, rental_reviews |

Key constraints:
- `rental_bookings`: `EXCLUDE USING gist (rental_listing_id WITH =, period WITH &&)`. Two live bookings for one car cannot overlap.
- `rental_availability`: the same exclusion pattern for blackout ranges.
- `webhook_events`: unique event id, so each webhook event is processed once.

Money is `NUMERIC` in the DB and `BigDecimal` in Java. Times are stored in UTC.

## 7. Core flows

### 7.1 Booking flow (the most asked-about part)

```
Renter                    Backend                         PostgreSQL                 Razorpay
  │  1. GET quote            │                                │                         │
  │ ───────────────────────► │ compute price, GST, fee,       │                         │
  │ ◄─────────────────────── │ deposit on server              │                         │
  │                          │                                │                         │
  │  2. POST booking         │  BEGIN                         │                         │
  │ ───────────────────────► │  SELECT … FOR UPDATE           │                         │
  │                          │  (rental_listings row) ───────►│ lock this car           │
  │                          │  check blackouts, notice       │                         │
  │                          │  INSERT booking PAYMENT_PENDING│                         │
  │                          │  hold_expires_at = now+10min ─►│ EXCLUDE gist checks     │
  │                          │                                │ overlap                 │
  │                          │  overlap → SQLState 23P01 ◄────│                         │
  │ ◄── 409 unavailable ──── │  COMMIT                        │                         │
  │                          │                                │                         │
  │  3. POST payments/initiate                                │                         │
  │ ───────────────────────► │ amount read from booking ──────┼────────────────────────►│ create order
  │  4. user pays in checkout                                 │                         │
  │  5. POST payments/{id}/verify                             │                         │
  │ ───────────────────────► │ re-check HMAC signature        │                         │
  │                          │ payment PAID + booking         │                         │
  │                          │ CONFIRMED (one transaction) ──►│                         │
  │                          │                                │                         │
  │                          │ 6. webhook (backup path) ◄─────┼─────────────────────────│
  │                          │ verify HMAC, dedupe event id,  │                         │
  │                          │ check amount matches booking   │                         │
```

State machine:

```
PENDING ──approve──► PAYMENT_PENDING ──paid──► CONFIRMED ──handover──► ACTIVE ──return──► COMPLETED ──► review
   │                       │                       │
   └─reject/cancel         └─timeout─► EXPIRED     └─cancel─► CANCELLED (tiered refund)
(instant-book listings skip PENDING)
```

### 7.2 Sale listing state machine

```
DRAFT ──submit──► PENDING_REVIEW ──approve──► ACTIVE ◄──resume── PAUSED
                       │                        │  └─pause──────►
                       └─reject (reason)        └─► SOLD / deactivated
                          back to DRAFT
```

Photos: the client asks for upload URLs, uploads straight to S3, then calls confirm. The server checks type and size.

### 7.3 Auth flow

```
Login ──► access JWT (15 min, kept in JS memory)
      └─► refresh token (opaque, HttpOnly, SameSite=Strict cookie, 7 days, stored HASHED in DB, has family_id)

Access token expires ──► POST /auth/refresh
        ├─ token valid   → issue new access + NEW refresh token, old one marked used (rotation)
        └─ token already used → someone replayed it → REVOKE THE WHOLE FAMILY (force re-login)
```

Other auth details: bcrypt strength 12. Auth endpoints limited to 10 per minute. OTP is 6 digits, 5-minute TTL, 5 attempts, 3 requests per 10 minutes, stored in Redis.

### 7.4 Payments

- `PaymentGateway` is a port. `DevPaymentGateway` (labelled simulated, HMAC-signed) and `RazorpayGateway` are adapters chosen by `PAYMENTS_GATEWAY`.
- The amount always comes from the booking in the DB. The client sends no amount.
- The verify endpoint and the webhook both converge on one state transition. The webhook ignores events whose amount does not match the booking, and rejects everything until its secret is configured.
- The Razorpay adapter is unit tested but has never run against Razorpay's servers.

### 7.5 Files

Public bucket for listing images. Private bucket for driving licences and RC documents, served only through short-lived presigned GET URLs after an authorization check. Host access to licences is audit-logged. Licence numbers are AES-GCM encrypted with `DATA_ENCRYPTION_KEY` (losing the key makes them unreadable).

### 7.6 Notifications and reviews

Notification rows are inserted in the same DB transaction as the state change they describe. Delivery is in-app only (a bell with unread count). The review average on the listing is updated under the listing lock.

## 8. API surface (REST, `/api/v1`)

| Area | Examples |
|---|---|
| auth | `/auth/register`, `/login`, `/refresh`, `/logout`, `/otp/login/*`, `/forgot-password`, `/reset-password` |
| users | `/users/me`, `/roles/seller`, `/roles/dealer`, `/roles/rental-partner` |
| catalogue and buy | `/catalogue/brands`, `/listings`, `/listings/{id}`, `/listings/compare`, `/favourites`, `/listings/{id}/enquiries`, `/listings/{id}/test-drives` |
| sell | `/seller/listings`, `/seller/listings/{id}/submit`, `/images/upload-urls`, `/dashboard` |
| rent | `/rentals`, `/rentals/{id}/quote`, `/rentals/{id}/availability` |
| bookings | `/bookings`, `/bookings/{id}/cancel`, `/cancellation-preview`, `/receipt`, `/licence/*` |
| payments | `/payments/initiate`, `/payments/{id}/verify`, `/payments/webhook/razorpay` |
| partner | `/partner/rentals`, `/partner/bookings/{id}/approve`, `reject`, `handover`, `return` |
| admin | `/admin/listings`, `/admin/rentals`, `/admin/users`, `/admin/overview` |
| other | `/notifications`, `/insights/price-hint`, `/insights/recommendations`, `/config/business-rules` |

## 9. Frontend architecture

- Feature folders (`features/rentals`, `listings`, `sell`, `bookings`, `partner`, `admin`, `authentication`, and others), each with `api.ts`, pages and components.
- TanStack Query for server state. Zustand for auth, compare tray and toasts. React Hook Form with Zod for forms.
- Route guards by role. Filters live in the URL so searches are shareable. Pages are lazy loaded.
- `apiClient` attaches the in-memory token and serialises refreshes within a tab.

## 10. Deployment view

- Local: `docker compose --profile app up` runs Postgres, Redis, S3Mock, Mailpit, backend and frontend (nginx). Kafka is optional (`--profile events`) and unused.
- Target: backend containers behind a TLS load balancer, managed PostgreSQL and Redis, S3, SMTP or SES. `/api` is served from the same origin as the SPA because the refresh cookie is `SameSite=Strict`.
- Health: `/actuator/health`. The backend is stateless and scales horizontally. The expiry scheduler is cleanup only, so multiple instances are safe.

## 11. Scalability and failure points

| Pressure point | Approach now | Next step |
|---|---|---|
| Read-heavy search | Indexed SQL queries | Read replica, cache listing detail, OpenSearch behind a `SearchService` interface |
| Hot cars at booking time | Per-vehicle row lock | Fine until a single car is extremely hot |
| Image traffic | Direct to S3 | CDN in front of the public bucket |
| Async work (email, SMS) | Not built | Transactional outbox plus queue consumers |
| Instance restart during hold | Holds are DB rows, expiry is time-based, queries ignore expired holds | None needed |
| Payment callback lost | Signed webhook, deduped by event id | Reconciliation job against the gateway |
| Duplicate webhook | Unique `webhook_events` id | |
| Secret leak | Env or secret manager, prod refuses dev JWT secret | Key rotation plan for the data key |

## 12. Planned versus built

`docs/02-architecture.md` describes a larger target. These parts are not implemented: Kafka and the outbox, WebSocket (STOMP) push, the inspections module, AI or LLM filter extraction, a dedicated search module, an ArchUnit boundary test, the `{success,data}` response envelope as written there, the SMS provider adapter, email/SMS/push delivery of notifications, and booking extensions. Kafka only appears in Compose. Say this plainly in an interview.

## 13. Key design decisions and trade-offs

1. **Modular monolith over microservices.** Booking and payment must commit together. Splitting would force sagas for a team and traffic level that do not need it.
2. **Database constraint plus row lock for overlap.** Application-only checks race. The lock gives clean errors and serialises per car. The constraint guarantees correctness if the code is wrong.
3. **Hold as a booking row.** Holds fall under the same exclusion constraint, so there is one source of truth. Cost: expired holds must be ignored or swept.
4. **Ports and adapters for payments, mail, SMS, storage.** Dev behaviour is labelled and swappable. Prod refuses to start with a fake SMS mode rather than pretend.
5. **Server-side pricing.** Prevents tampering. Rates live in config properties and are exposed at `/config/business-rules`.
6. **Short access token plus rotating refresh cookie.** Limits XSS exposure and detects token theft. Cost: up to 15 minutes of stale access after suspension.
7. **Presigned uploads.** Offloads bandwidth, but validation must happen at confirm time.
8. **Trust Profile.** Every vehicle fact is Verified, Seller-provided or Unavailable. Demo facts are never shown as Verified.
9. **Notifications in the same transaction.** Simple and reliable, but delivery is tied to the request. An outbox would decouple it.

## 14. Interview questions with explanations

### A. Architecture

**Q1. Why a modular monolith and not microservices?**
Booking and payment must commit atomically: "booking becomes CONFIRMED" and "payment becomes PAID" happen in one transaction. Splitting them into services would need a saga or two-phase commit, plus retries and compensation. For the current traffic and team size that cost has no benefit. Modules keep the code boundaries clean (`api → service → repo`), so a module such as notifications or search can be extracted later if load demands it.

**Q2. What are the weak points of a monolith here, and how would you evolve it?**
One deploy unit means a bug in any module can affect the others, and everything scales together. Evolution path: add read replicas and caching first. Then add a transactional outbox with a queue so async work (email, SMS, search indexing) runs in separate consumers. Extract notifications or search first, because they have the loosest coupling to the transactional core.

**Q3. Why is the backend stateless, and why does that matter?**
No session lives in server memory. Identity comes from the JWT, short-lived data lives in Redis, and business data lives in PostgreSQL. Any instance can serve any request, so you can run several behind a load balancer and replace them freely.

**Q4. Why Redis if PostgreSQL is already there?**
OTPs and rate-limit counters are short-lived, high-frequency and TTL-based. Redis expires keys natively and handles frequent small writes cheaply. Putting them in PostgreSQL would add write load and cleanup jobs for data that has no long-term value.

### B. Concurrency and double booking

**Q5. How do you prevent two users booking the same car for overlapping dates?**
Three layers:
1. The booking transaction locks the car's `rental_listings` row with `SELECT … FOR UPDATE`, so concurrent booking attempts for that car run one at a time.
2. It then checks blackouts, minimum notice and duration, and inserts the booking.
3. A PostgreSQL exclusion constraint on `(rental_listing_id, period)` rejects any overlapping insert. The error code `23P01` is mapped to HTTP 409.

The lock gives clean ordering and good error messages. The constraint is the final guarantee, so even a bug in application code cannot create a double booking. A 50-thread race test verifies this against a real database.

**Q6. Why not just check availability in code before inserting?**
Check-then-insert is a race: two requests both see "free" and both insert. Only the database can enforce the rule atomically.

**Q7. Why not a Redis distributed lock?**
It adds another failure mode (lock expiry, network partition, clock issues) and is not authoritative, because the database would still need the constraint. The row lock already lives in the same system as the data, so it is simpler and safer.

**Q8. Why not optimistic locking with a version column?**
Under contention for a popular car, many requests would fail and retry. A pessimistic lock per car makes them queue briefly instead. Contention is limited to one car, so other cars are unaffected.

**Q9. What is a hold, and how does it expire?**
A hold is a booking row in `PAYMENT_PENDING` with `hold_expires_at` ten minutes ahead. It sits in the same exclusion constraint, so the dates are reserved while the user pays. A scheduled job marks expired holds `EXPIRED` and frees the range. Search queries also ignore holds past their expiry time, so correctness does not depend on the job running on time. This is also why running several instances is safe.

**Q10. A hold expires, then the payment succeeds. What happens?**
The planned design: if the dates are still free, re-acquire and confirm. Otherwise auto-refund and notify the user. Check `BookingLifecycle` (the `PaidOutcome` type) for the exact behaviour before stating it as implemented.

### C. Payments

**Q11. Why does the client never send the amount?**
A client can be modified. The server reads the amount from the booking it already priced. The webhook also ignores events whose amount does not match the booking.

**Q12. Why both a verify endpoint and a webhook?**
Verify handles the normal case quickly: the user returns to the site and the server confirms the signature. The webhook covers users who pay and then close the tab or lose connection. Both lead to the same state transition, so the outcome is the same whichever arrives first.

**Q13. How do you handle duplicate webhooks?**
`webhook_events` has a unique event id. A second delivery of the same event fails the insert and is ignored, which makes processing idempotent.

**Q14. How is the webhook authenticated?**
Razorpay signs the raw body with a shared secret (HMAC). The server recomputes the HMAC and compares. If the secret is not configured, the endpoint rejects everything.

**Q15. Why a `PaymentGateway` interface?**
It is a port-and-adapter design. `DevPaymentGateway` (clearly labelled as simulated) and `RazorpayGateway` implement the same interface, and a config value picks one. Business logic does not change when the provider does, and tests need no real gateway.

**Q16. What is not proven yet?**
The Razorpay adapter has unit-tested signature logic but has never run against Razorpay's servers. Say you would test it in test mode and use Razorpay's "send test webhook" first.

### D. Authentication and security

**Q17. Why a short access token plus a refresh cookie?**
The access token is in memory, not localStorage, so XSS cannot easily steal a long-lived credential. The refresh token is HttpOnly, so JavaScript cannot read it. A stolen access token is useful for at most 15 minutes.

**Q18. What is refresh-token rotation and why use it?**
Each refresh issues a new refresh token and invalidates the old one. If an old token is presented again, either an attacker or the user is replaying it, so the server revokes the whole family. This limits the damage from a stolen token.

**Q19. Why store the refresh token hashed?**
If the database leaks, the attacker cannot use the stored values directly, the same reason passwords are hashed.

**Q20. What CSRF protection is there?**
The refresh cookie is `SameSite=Strict`, and all other calls use a Bearer header that browsers do not attach automatically. nginx proxies `/api` so the cookie stays same-origin.

**Q21. What are the known weaknesses?**
A suspended user's already-issued access token works until it expires (at most 15 minutes). Two tabs refreshing at the same instant can look like token reuse and end the session. The frontend serialises refreshes within one tab to reduce this.

**Q22. How are sensitive documents protected?**
Licence numbers are AES-GCM encrypted with a key from an environment variable. Licence photos and RC documents go to a private bucket and are served only through short-lived presigned URLs after an authorization check. Host access is audit-logged. Listing images are the only public files.

**Q23. How do you authorize actions?**
Method-level role checks (`@PreAuthorize`) plus ownership checks in services, so a seller cannot edit another seller's listing even with the right role. Admin endpoints require the ADMIN role.

**Q24. What rate limits exist?**
Auth endpoints: 10 per minute. OTP: 3 requests per 10 minutes, 5 verification attempts, 5-minute expiry. Counters live in Redis.

### E. Data and consistency

**Q25. Why PostgreSQL?**
ACID transactions, and exclusion constraints with range types (`tstzrange`, `btree_gist`), which solve the overlap problem inside the database.

**Q26. How do you handle money?**
`NUMERIC` in the database and `BigDecimal` in Java, never floating point. Currency is INR. Prices, GST, platform fee, deposit and refund tiers are computed on the server from configurable rules.

**Q27. How do you handle time zones?**
Store UTC (`timestamptz`), present in the user's zone (Asia/Kolkata for India).

**Q28. How are schema changes managed?**
Flyway versioned migrations (V1 to V6), forward-only. Hibernate runs with `ddl-auto: validate`, so the app fails at startup if entities and schema disagree. Take a backup before each migration.

**Q29. How do notifications avoid being lost or sent for rolled-back actions?**
The notification row is written in the same transaction as the change. If the transaction rolls back, the notification disappears with it. The trade-off is that delivery is tied to the request. A transactional outbox would decouple it.

**Q30. How is the review rating kept correct?**
Only the renter of a COMPLETED booking can review, once. The listing's average is updated while holding the listing lock, so concurrent reviews do not overwrite each other.

### F. Files

**Q31. Why presigned URLs for uploads?**
The browser uploads directly to S3, so large files never pass through the application server. The backend issues a URL after validating the declared type and size, then the client calls "confirm" and the server checks the stored object.

**Q32. What is risky about the local S3 setup?**
S3Mock does not enforce credentials or bucket policies, so private-bucket access control must be tested against real S3 before production.

### G. Frontend

**Q33. How is state managed?**
TanStack Query for server data (caching, refetching), Zustand for small client state (auth, compare tray, toasts), React Hook Form with Zod for forms and validation.

**Q34. Why keep search filters in the URL?**
Searches become shareable and bookmarkable, and the back button works.

**Q35. How does the frontend guard routes?**
Route guards check the user's roles, but this is only for UX. The backend enforces authorization on every call.

### H. Scaling, reliability and testing

**Q36. How would you scale to 100x traffic?**
Add read replicas, cache listing detail, put a CDN in front of images, move search to OpenSearch behind a `SearchService` interface, and add an outbox plus queue for async work. Booking contention is per car, so it scales until a single car is extremely hot.

**Q37. What if an instance crashes mid-booking?**
The transaction rolls back and no partial state remains. If it crashes after commit but before the response, the hold exists and expires on its own.

**Q38. How do you test concurrency and constraints?**
Integration tests against a real PostgreSQL (Testcontainers locally, a service container in CI), including a 50-thread race test. Mocks cannot exercise an exclusion constraint.

**Q39. How do you make dev integrations honest?**
Simulated SMS, payments and storage are labelled in logs and UI. In production, `sms.mode=provider` with no adapter makes the app refuse to start rather than pretend to send. The `prod` profile also refuses a development JWT secret.

**Q40. What would you do before launch?**
Build the SMS adapter, run Razorpay in test mode with webhook checks, do a legal review of GST, refund tiers, terms and licence data handling, use real S3 with correct bucket policies, and add error tracking and log retention.

### I. Trade-offs and "what would you change"

**Q41. What would you change if you started again?**
Introduce the outbox early so email and SMS delivery are decoupled from requests, and add reconciliation against the payment gateway for missed webhooks.

**Q42. What is in your design docs but not in the code?**
Kafka and the outbox, WebSocket push, an inspections module, AI features, a dedicated search module, and an ArchUnit boundary test. Say so plainly. It shows you separate design intent from shipped code.

## 15. Quick revision cheat sheet

| Topic | One-line answer |
|---|---|
| Architecture | Modular monolith, stateless, one PostgreSQL |
| Double booking | Row lock + gist exclusion constraint, 23P01 → 409 |
| Hold | Booking row in PAYMENT_PENDING with 10-minute expiry |
| Payment trust | Server amount, HMAC verify, signed deduped webhook |
| Auth | 15-min JWT in memory + rotating hashed refresh cookie, family revoke on reuse |
| Files | Presigned S3 URLs, private bucket for licences, AES-GCM for licence numbers |
| Ports and adapters | PaymentGateway, mail, SMS, storage |
| Scaling next steps | Replicas, cache, CDN, OpenSearch, outbox + queue |
| Honest gaps | Kafka, WebSocket, AI, SMS adapter, live Razorpay test |

## 16. Where to look in the code

| Topic | Path |
|---|---|
| Booking lock and lifecycle | `backend/src/main/java/com/autohive/bookings/service/` |
| Pricing | `backend/src/main/java/com/autohive/rentals/service/RentalPricing.java` |
| Payment port and adapters | `backend/src/main/java/com/autohive/payments/service/` |
| Webhook | `backend/src/main/java/com/autohive/payments/api/PaymentWebhookController.java` |
| Refresh rotation | `backend/src/main/java/com/autohive/auth/service/RefreshTokenService.java` |
| Security config | `backend/src/main/java/com/autohive/config/SecurityConfig.java` |
| Overlap constraints | `backend/src/main/resources/db/migration/V4__rentals_bookings_payments.sql` |
| Race test | `backend/src/test/java/com/autohive/bookings/BookingAvailabilityIntegrationTest` |
