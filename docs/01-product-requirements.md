# AutoHive: Product Requirements Document

Status: Draft v1 (planning phase, no code yet)
Market: India (INR, +91 mobile numbers, Indian RTO registration formats)

## 1. Vision

One account, three experiences: **buy** pre-owned cars, **sell** a car, **rent** a self-drive car. Trust is the differentiator: every fact on a listing is labelled *Verified*, *Seller-provided* or *Not available*.

## 2. Personas

| Persona | Goal | Key needs |
|---|---|---|
| Buyer (Customer) | Find a trustworthy used car | Filters, trust profile, compare, test drive, callback |
| Individual Seller | Sell own car quickly | Guided listing, price estimate, enquiries inbox |
| Dealer | List inventory at volume | Multi-listing dashboard, performance stats |
| Renter (Customer) | Book a self-drive car | Availability by date, clear total price, safe payment |
| Rental Partner (owner/company) | Earn from idle cars | Calendar, pricing, request approval, earnings |
| Administrator | Keep marketplace safe | Moderation, document verification, payments, refunds |

A user holds a **set** of roles (CUSTOMER is default; SELLER, DEALER, RENTAL_PARTNER, ADMIN are added via onboarding or admin grant).

## 3. Scope decisions

- Modular monolith. Single Spring Boot deployable, modules separated by package and by public service interfaces.
- Buy/sell = enquiry + test drive + callback. No purchase-amount payments in v1.
- Rental payments via Razorpay **test mode**, behind a `PaymentGateway` interface. A `DevPaymentGateway` adapter exists for local use and is labelled "SIMULATED" in UI, API and logs. It never reports success without going through the same backend verification path.
- AI behind `AiProvider` interface. App works with provider disabled (rule-based fallback for filter extraction; formula-based price estimator).
- Seed data is flagged `is_demo = true` and shown with a "Demo data" label. No demo vehicle carries a "Verified" badge unless a seeded demo inspection exists, and those display "Demo inspection".

## 4. Functional requirements

IDs are used for traceability in the roadmap.

### A. Auth and users
- FR-A1 Register (email, mobile, password); FR-A2 login/logout; FR-A3 email verification (token link); FR-A4 mobile verification (OTP); FR-A5 OTP login; FR-A6 forgot/reset password; FR-A7 JWT access (15 min) + rotating refresh (7 d), reuse detection; FR-A8 RBAC; FR-A9 profile + photo upload; FR-A10 deactivate account (soft delete, listings hidden, active bookings block deactivation).
- SMS/email delivery go through `OtpSender` / `EmailSender` interfaces. Dev adapters log to console and are labelled.

### B. Buy
- FR-B1 Browse/paginate; FR-B2 text search brand/model/variant; FR-B3 filters: price, year, km, fuel, transmission, body type, owners, city; FR-B4 sort: relevance, price asc/desc, newest; FR-B5 filter state in URL.
- FR-B6 Detail page with gallery, specs, trust profile, seller card, similar cars.
- FR-B7 Actions: contact seller (enquiry), callback request, test drive request, favourite, compare (max 3), share link.
- FR-B8 Compare page: price, year, km, mileage, engine cc, fuel, transmission, safety features, owners.

### C. Sell
- FR-C1 Eight-step wizard with draft autosave (server-side draft listing).
- FR-C2 Photo upload to S3 (presigned URL), type/size validation.
- FR-C3 Submit moves listing DRAFT → PENDING_REVIEW. Admin approves (ACTIVE) or rejects with reason. Seller can pause, edit (edits to price/photos on ACTIVE listing re-trigger review only for photo/document changes), mark SOLD.
- FR-C4 Seller dashboard: listings by status, views, favourites, enquiries, test drives, simple performance chart.

### D. Rent
- FR-D1 Search by pickup/drop location + datetime window; results contain only vehicles with no overlapping blocking booking/hold/blackout.
- FR-D2 Filters: price, category, transmission, fuel, seats.
- FR-D3 Detail page with pricing, deposit, km allowance, policies, partner info.
- FR-D4 Price quote endpoint (server-calculated): base (daily/hourly), deposit (separate line, refundable), GST, platform fee, total.
- FR-D5 Booking flow: hold → driver details + licence upload → terms → pay → confirm.
- FR-D6 Booking states: PENDING, PAYMENT_PENDING, CONFIRMED, ACTIVE, COMPLETED, CANCELLED, EXPIRED.
- FR-D7 My bookings (upcoming/past), cancel per policy, request extension (partner approves, availability rechecked), receipt PDF, review after COMPLETED.

### E. List car for rent
- FR-E1 Vehicle + RC/insurance document upload; FR-E2 pricing, deposit, km limits, cancellation policy; FR-E3 availability calendar (blackout dates); FR-E4 pickup locations; FR-E5 request approval mode (instant book vs approve); FR-E6 ongoing rentals, earnings, history.
- Listing becomes bookable only after admin verifies ownership documents.

### F. Trust and verification
- FR-F1 Trust Profile per vehicle with fields each tagged `VERIFIED | SELLER_PROVIDED | UNAVAILABLE`.
- FR-F2 Inspection with configurable criteria (weights stored in DB); score = weighted sum, shown only when an inspection exists.
- FR-F3 A badge renders only from a verification record created by an admin/inspector. Absence renders "Not available", never "Clean history".

### G. AI
- FR-G1 Price estimator: configurable coefficients table (base depreciation per brand/segment, km, condition, city factor). Output is a range with "Indicative estimate" disclaimer.
- FR-G2 Recommendations: scored by budget fit, brand/fuel preference, city, search history, favourites. Cold start falls back to newest/popular.
- FR-G3 Conversational search: text → `SearchFilters` JSON → normal search API. Provider interface; rule-based parser fallback; UI shows parsed filters as editable chips.

### H. Engagement
- Wishlist, recently viewed, search history, saved searches, price-drop and new-listing alerts (Kafka consumers), booking reminders (scheduler), email + in-app notifications, reviews and ratings for vehicles, sellers, partners. WebSocket (STOMP) only for in-app notification push and booking status on checkout; all else polls/refetches.

### I. Payments
- FR-I1 Initiate (creates gateway order, server-side amount); FR-I2 status tracking; FR-I3 verify signature server-side after checkout callback; FR-I4 signed webhook (HMAC) is the source of truth, idempotent by event id; FR-I5 refunds (policy-based or admin-initiated) with status; FR-I6 deposit ledger (HELD, RELEASED, FORFEITED partial); FR-I7 receipts; FR-I8 failure handling releases hold after expiry.
- No card data stored or touched; Razorpay Checkout handles it.

### J. Admin
- Separate route tree `/admin` and role-gated API `/api/v1/admin/**`. Users, sellers, dealers, partners, listing moderation, document verification (private S3 + short-lived signed URLs), inspections, bookings, payments, refunds, reports, complaints, review moderation, analytics. Every admin write is audit-logged.

## 5. Non-functional requirements

| Area | Requirement |
|---|---|
| Performance | List/search p95 < 400 ms at 100k listings (indexed Postgres); detail p95 < 250 ms with Redis cache |
| Correctness | No overlapping active rental bookings, enforced by DB exclusion constraint |
| Security | OWASP ASVS L2 targets; BCrypt(12); rate limit on auth/OTP/search; private documents; CORS allowlist; secrets via env |
| Reliability | Idempotent webhooks and Kafka consumers; outbox for events tied to DB changes |
| Observability | Structured logs with request id, Actuator health/metrics |
| Accessibility | WCAG 2.1 AA for core flows; keyboard navigable; semantic HTML |
| Responsiveness | Mobile-first, breakpoints 360 / 768 / 1280 |
| Privacy | Licence/ID images visible only to owner, relevant rental partner (post-confirmation) and admins; access audited |
| Portability | Everything runs via `docker compose up`; S3 via MinIO locally |
| Testability | Core rules covered by unit + integration tests (Testcontainers Postgres) |

## 6. Key user journeys

1. **Buyer**: Landing → search "SUV Hyderabad" → filters (URL persisted) → detail → trust profile → favourite → compare 2-3 → request test drive (login prompt if anonymous, returns to page) → notification when seller responds.
2. **Seller**: Register → become seller → wizard (draft autosaves) → price estimator suggestion → submit → PENDING_REVIEW → admin approves → ACTIVE → dashboard shows views/enquiries → respond to enquiry.
3. **Renter**: Rent page → pickup city + dates → results → detail → quote → "Reserve" creates 10-min hold → driver details + licence upload → terms → Razorpay checkout → webhook confirms → CONFIRMED + notification + receipt. If hold lapses → EXPIRED, vehicle free again.
4. **Rental partner**: Onboard → add vehicle + docs → admin verifies → set calendar/pricing → receive request (if approval mode) → approve → track active rental → earnings.
5. **Admin**: Review queue → open listing → check documents → approve/reject with reason → audit entry → seller notified.
6. **Cancellation/refund**: Renter cancels → policy computes refund → refund record → gateway refund → webhook updates status → deposit released.

## 7. Out of scope for v1
Purchase payments, financing, insurance sales, servicing, roadside assistance, native mobile apps, live KYC/RTO API integration (interface only), real SMS/email providers beyond adapters, Elasticsearch (design-ready).

## 8. Risks and open questions

1. **Toolchain**: no JDK/Maven found on this machine. Need JDK 21 (or build inside Docker). See roadmap, Milestone 0.
2. **Vehicle master data** (brand/model/variant): seed a curated dataset; no external API assumed.
3. **Platform fee, GST rate, deposit rules**: configurable defaults (GST 18% on rental, platform fee 10%) are placeholders pending your business input.
4. **Licence verification**: v1 is manual admin review; automated verification deferred.
5. **Images**: demo listings use placeholder or openly licensed images (e.g. Unsplash/Wikimedia with attribution file). Needs your preference.
