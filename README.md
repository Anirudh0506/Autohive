# AutoHive

[![CI](https://github.com/Anirudh0506/Autohive/actions/workflows/ci.yml/badge.svg)](https://github.com/Anirudh0506/Autohive/actions/workflows/ci.yml)

Automotive marketplace for India: buy pre-owned cars, sell your car, rent self-drive cars. One account for all three.

**Status: Milestones 0 to 7 complete** (auth, buy, sell, rent, bookings, simulated payments, partner and admin tools,
in-app notifications, reviews, signed payment webhook, admin overview). Backend: 164 tests. Frontend: 109 tests. Browser-verified end to end.
No machine-learning model is used. Production deployment is not done. See [deployment notes](docs/07-deployment.md) for the launch blockers. See [docs/06-roadmap.md](docs/06-roadmap.md).

| Area | Choice |
|---|---|
| Backend | Java 21, Spring Boot 3.4, Spring Security (JWT), Spring Data JPA, Flyway, PostgreSQL, Redis |
| Frontend | React 18, TypeScript, Vite, Tailwind CSS 4, React Router, TanStack Query, Zustand, React Hook Form, Zod |
| Local infra | Docker or Podman Compose: PostgreSQL, Redis, S3Mock (S3-compatible), Mailpit (email sink), optional Kafka |
| Docs | [docs/](docs/): PRD, architecture, database, API, frontend, roadmap, [business rules](docs/business-rules.md) |

## Engineering highlights
- **No double bookings:** per-vehicle row lock plus a PostgreSQL exclusion constraint on the booking period, proven by a 50-thread race test.
- **Server-side money:** price, GST, fee, deposit and refund tiers are computed on the server from configurable rules. The client never sends an amount.
- **Payments behind a port:** `PaymentGateway` interface with a labelled development adapter and a Razorpay adapter. Every payment is verified by HMAC on the backend, and a signed, de-duplicated webhook covers customers who never return to the site.
- **Privacy:** driving licence numbers are AES-GCM encrypted, photos go to a private bucket, host access is audited, reviews show first name and last initial only.
- **Honest data:** a Trust Profile marks every vehicle fact as Verified, Seller-provided or Unavailable. Demo content is labelled and loads only in the `dev` profile.
- **Quality:** layered Spring Boot modules, Flyway migrations, Testcontainers-style integration tests, React Testing Library with MSW, GitHub Actions CI.

## What works in Milestones 2 to 7
- **Price hint for sellers:** the sell wizard shows the 25th to 75th percentile of asking prices of comparable ACTIVE listings (same model, manufacture year within 2) with the sample size, and a button to adopt the middle value. It returns nothing below 3 comparables, excludes the seller's own cars, rounds to ₹1,000, and states that it is not a valuation. Demo listings count only in dev and the response says so.
- **Recommended for you:** home-page section for signed-in users, scored from their saved cars (body type, brand, fuel, price band). It explains what it used, and shows nothing when the user has no saved cars. No tracking and no model.
- **Admin overview** (`/admin`): work waiting for review, users, listings, bookings, 14-day booking chart, and rental money (collected, refunded, net held, platform fees). Demo data is excluded and simulated money is flagged.
- **Notifications:** in-app bell with unread count for booking requests, approvals, confirmations, cancellations, completed trips, listing decisions and reviews. Written in the same transaction as the change they describe.
- **Reviews:** only the renter of a COMPLETED booking can review, once. The listing's average is kept up to date under the listing lock and shown on cards and car pages.
- **Payment webhook:** `POST /api/v1/payments/webhook/razorpay` checks the HMAC signature, processes each event id once, and ignores amounts that do not match the booking. Rejects everything until `RAZORPAY_WEBHOOK_SECRET` is set.
- **Buy:** catalogue, filtered search with URL state, car pages with a Trust Profile (every fact is Verified, Seller-provided
  or Unavailable; no demo fact is ever shown as Verified), wishlist, compare (up to 3), enquiries, test-drive requests.
- **Sell:** 8-step listing wizard with photos, seller dashboard, admin moderation (approve or reject with reason).
- **Rent:** availability-aware search, price breakdown computed by the server (GST, platform fee, refundable deposit),
  checkout, 10-minute hold, driver details, licence photo (private bucket, licence number encrypted with AES-GCM),
  cancellation with tiered refunds, receipts, partner dashboard (cars, blackout dates, approve or reject, handover and
  return), admin approval of rental listings.
- **Double-booking protection:** every booking write locks the rental row, and a PostgreSQL exclusion constraint is the
  final guard. A 50-thread race test passes.
- Demo data (35 sale listings, 16 rentals) loads only in the `dev` profile, is labelled "Demo", and uses Wikimedia Commons
  photos with attribution on `/credits`.

## What works in Milestone 1

- Register, login (email or mobile + password), OTP login (after mobile verification), logout.
- Access JWT (15 min) plus rotating opaque refresh token in an HttpOnly, SameSite=Strict cookie. Replaying an old
  refresh token revokes the whole session family.
- Email verification, forgot/reset password, change password, account deactivation.
- Roles: CUSTOMER, SELLER, DEALER, RENTAL_PARTNER, ADMIN. Sellers enable themselves. Dealers and rental partners apply and
  an admin approves. Admin APIs for users, roles, suspension, applications.
- Profile editing and profile photo upload (presigned upload, server-side type and size checks).
- Rate limiting on auth endpoints and OTP requests, audit log, global error envelope, OpenAPI docs.
- Configurable business rules (GST, fees, hold time, refund tiers) for rental and resale, exposed at
  `GET /api/v1/config/business-rules`.

### Simulated integrations (clearly labelled, never presented as live)

| Integration | Dev behaviour | Production |
|---|---|---|
| SMS (OTP) | `LoggingOtpSender` prints the OTP to the backend log as `[DEV-SIMULATED SMS, not sent]` | No adapter yet. With `SMS_MODE=provider` the app refuses to start rather than pretend. |
| Email | SMTP to Mailpit in Docker (http://localhost:8025). Without Docker, `MAIL_MODE=log` writes to the log. | SMTP / SES (`MAIL_MODE=smtp`) |
| Object storage | S3Mock locally. It does **not** enforce credentials or bucket policies. | AWS S3 |
| Payments | `DevPaymentGateway` (`gateway: DEV_SIMULATED`, HMAC-signed, labelled in the UI). The server re-verifies every payment and takes the amount from the booking. No real money moves. | `RazorpayGateway` (`PAYMENTS_GATEWAY=razorpay` plus `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`). Signature logic is unit tested. **Not yet run against Razorpay's servers**, so try it with test-mode keys first. |

## Screenshots
| Car page with live price | Checkout (simulated payment) |
|---|---|
| ![Rental detail](docs/screenshots/rent-detail.jpg) | ![Checkout](docs/screenshots/checkout.jpg) |
| Partner dashboard | Admin verification queue |
| ![Partner](docs/screenshots/partner-dashboard.jpg) | ![Admin](docs/screenshots/admin-rental-queue.jpg) |
| Admin overview (simulated money is labelled) | |
| ![Overview](docs/screenshots/admin-overview.jpg) | |

## Run with Docker (everything)

Prerequisites: Docker (or Podman with a compose provider).

```bash
cp .env.example .env            # development-only values; edit ports if needed
docker compose --profile app up --build
```

| URL | What |
|---|---|
| http://localhost:5173 | App (nginx serves the SPA and proxies `/api` to the backend) |
| http://localhost:8080/swagger-ui.html | API docs |
| http://localhost:8025 | Mailpit (verification and reset emails) |

Dev administrator (from `.env`): `admin@autohive.local` / `ChangeMe-Dev-1234`. Change or blank these values in `.env`
to disable the bootstrap admin. OTP codes appear in the backend log: `docker compose logs backend | grep SIMULATED`.

If a host port is taken (for example a local Redis on 6379), change `REDIS_HOST_PORT` / `POSTGRES_HOST_PORT` /
`BACKEND_PORT` / `FRONTEND_PORT` in `.env`.

## Run locally (hot reload)

Prerequisites: JDK 21, Node 22 (`.nvmrc`), Docker for the infrastructure containers. Maven is provided by `./mvnw`.

```bash
cp .env.example .env
docker compose up -d postgres redis s3mock mailpit     # infra only

# Backend (http://localhost:8080)
cd backend
export SPRING_PROFILES_ACTIVE=dev
# Match .env if you changed ports. Defaults below match the compose file.
export REDIS_PORT=6379                                   # use REDIS_HOST_PORT from .env
export BOOTSTRAP_ADMIN_EMAIL=admin@autohive.local BOOTSTRAP_ADMIN_PHONE=+919999900000 BOOTSTRAP_ADMIN_PASSWORD='ChangeMe-Dev-1234'
export MAIL_MODE=smtp SPRING_MAIL_HOST=localhost SPRING_MAIL_PORT=1025   # optional: send to Mailpit
./mvnw spring-boot:run

# Frontend (http://localhost:5173, proxies /api to :8080)
cd frontend
npm install
npm run dev
```

The `dev` profile supplies development defaults for the database password, JWT secret and storage keys. The `prod`
profile refuses to start with a development JWT secret.

**Troubleshooting:** if the site shows 502 after you rebuild only the backend, restart the frontend container
(`docker compose --profile app restart frontend`). nginx resolves the backend address once at start-up.

## Tests

```bash
# Backend: unit + integration tests against a real PostgreSQL started by Testcontainers (needs Docker).
# GitHub Actions uses a PostgreSQL service container with TEST_DB_URL instead.
cd backend && ./mvnw verify

# Backend without Docker-in-Docker: point at an existing database
TEST_DB_URL=jdbc:postgresql://localhost:5432/autohive TEST_DB_USER=autohive TEST_DB_PASSWORD=... ./mvnw verify

# Frontend
cd frontend && npm run typecheck && npm test && npm run build
```

Testcontainers with Podman: set `DOCKER_HOST` to the Podman socket and `TESTCONTAINERS_RYUK_DISABLED=true`, or use
`TEST_DB_URL` as above. Without a local JDK you can run the backend suite in a container:

```bash
docker run --rm -v "$PWD/backend":/w -w /w maven:3.9-eclipse-temurin-21 mvn -B test   # plus TEST_DB_* env, see CI
```

Test data created by the suite lives in whatever database `TEST_DB_URL` points at. Use a throwaway database.

## Project layout

```
backend/    Spring Boot modular monolith (com.autohive.{auth,users,common,config,...})
frontend/   React app (features/, components/, services/, store/, routes/)
docs/       Product and engineering documents
docker-compose.yml  .env.example  .github/workflows/ci.yml
```

## Security notes

- Secrets come from environment variables. `.env` is git-ignored. Values in `.env.example` and the `dev` profile are
  development placeholders only.
- Access tokens live in memory in the browser, never in localStorage. The refresh token is HttpOnly.
- Suspended or deactivated users lose refresh ability immediately. An already-issued access token stays valid until it
  expires (at most 15 minutes).
- Known limitation: two browser tabs refreshing in the same instant can present the same refresh token twice, which the
  server treats as reuse and ends the session. The frontend serialises refreshes within a tab.

## Known gaps (planned)

Booking extensions, email/SMS/push notification delivery, host replies to reviews, AI features, Kafka consumers (Kafka is
provisioned but unused), production SMS adapter, deployment docs. Demo photos are hot-linked from Wikimedia Commons.
Refund tiers, GST and fee rates are development assumptions pending business and legal review.
New env vars: `DATA_ENCRYPTION_KEY`, `autohive.payments.gateway`, `autohive.scheduling.enabled`. Terms and privacy pages are placeholders pending legal review.
