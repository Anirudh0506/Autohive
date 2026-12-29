# AutoHive: Development Roadmap

Each milestone ends with: summary, files created/modified, decisions, tests run and fixed, incomplete items, run instructions. Nothing is marked done if it is static UI only.

## Milestone 0: Environment (before code)
- Install JDK 21 and Maven (or run backend builds in a Docker `maven:3.9-eclipse-temurin-21` container). Currently missing on this machine. Node 26 and Docker are present. Node 26 is very new; pin Node 22 LTS via `.nvmrc` and use it if available.
- `git init`, repo skeleton, `.gitignore`, `.env.example`, compose with Postgres, Redis, Kafka (KRaft), MinIO, Mailpit.

## M1: Foundation, auth, users
Backend: Maven project, config profiles, `common` (envelope, exceptions, audit, clock), Flyway V1 (identity tables), Spring Security + JWT + refresh rotation, OTP (Redis), email/OTP adapters (dev), rate limiting, profile + photo upload (MinIO), roles, deactivation, OpenAPI.
Frontend: Vite app, Tailwind theme, design-system primitives, API client with refresh, auth pages, route guards, profile page, app shell.
Tests: auth service, token rotation/reuse, role access, controller tests, form validation.
Exit: register → verify → login → edit profile works end to end in compose.

## M2: Catalogue, listings, search
Flyway V2 (catalogue, vehicles, listings, trust facts), brand/model/variant seed (~12 brands), `SearchService` Postgres impl with all filters and sorts, listing detail, image upload flow, URL-persisted filters, landing page v1 and Buy page.
Tests: search criteria/repository tests (Testcontainers), filter URL tests.

## M3: Buy and sell workflows
Sell wizard with server drafts, moderation state machine, enquiries, callbacks, test drives, favourites, compare, recently viewed, seller dashboard, share link, report listing. Admin moderation API (UI in M6).
Tests: state machine, ownership, enquiry flows.

## M4: Rentals and bookings (highest risk, built carefully)
Flyway V3 (rentals, availability, bookings with exclusion constraint), quote engine, hold creation with row lock, expiry job, availability search, partner onboarding and rental listing management, booking state machine, approval mode, cancellation preview, extensions.
Tests: overlap rejection, 50-thread concurrent booking test on Testcontainers (exactly one winner), expiry frees range, boundary conditions (back-to-back bookings allowed with `[)`), blackout overlap, state transitions.

## M5: Payments, notifications, reviews
Gateway interface, Razorpay test adapter, dev adapter (labelled), initiate/verify/webhook with idempotency, refunds, deposit ledger, receipts PDF, outbox + Kafka relay, notification consumers (in-app, email), WebSocket push, reminders scheduler, price-drop and saved-search alerts, reviews and aggregates.
Tests: signature verification (valid/invalid/replay), late payment after expiry, duplicate webhooks, refund math.
Needs from you: Razorpay test keys (optional; dev adapter otherwise).

## M6: Admin, verification, analytics
Admin portal UI and APIs: users, partners/dealers, moderation, document verification with signed URLs, inspections and criteria, bookings/payments/refunds, reports, complaints, review moderation, analytics, audit log viewer. Trust Profile UI finalised.
Tests: permission matrix, audit entries, inspection score calculation.

## M7: AI, recommendations, optimisation
Price estimator, recommendations, conversational search with provider interface and fallback, assistant UI, caching, index review (`EXPLAIN` on key queries), bundle size pass.
Tests: parser fallback, estimator determinism, provider outage.

## M8: Quality, Docker, deployment, docs
Seed data completion (30+ vehicles, partners, bookings, reviews, all flagged demo), Dockerfiles (multi-stage, non-root), compose profiles, GitHub Actions (backend, frontend, images), deployment guide for AWS, full README, critical-journey tests, accessibility and responsive pass, security checklist review (Snyk scan per workspace rules).

## Definition of done (every milestone)
Builds clean; tests green; no TODO placeholders in shipped paths; no secrets committed; OpenAPI current; migrations apply from empty DB; docs updated.

## Decisions needed from you
1. Install JDK 21 + Maven locally, or build via Docker only?
2. Confirm placeholder business rules: GST 18%, platform fee 10%, hold duration 10 minutes, default cancellation tiers (≥48 h: 100%, 24-48 h: 50%, <24 h: 0%).
3. Razorpay test keys now or use the dev adapter first?
4. Demo imagery: royalty-free stock links with attribution, or generated placeholders?
5. Proceed to Milestone 0 and 1 next?


## Status (updated)
M0 to M6 are implemented (M6 scope delivered: admin overview only; dealer verification, fraud flags and audit-log viewer are not built). M7 delivered as transparent statistics, not ML: seller price hint and saved-car recommendations. The production part of M8 (deployment, monitoring) is not started. See `07-deployment.md`.
