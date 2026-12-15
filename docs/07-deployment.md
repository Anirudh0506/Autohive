# AutoHive: Deployment notes

**Status: not production-ready.** The application builds into two container images and runs end to end with Docker Compose, but a
public launch needs the items under "Blockers" first. This document says what to do and what is still open. It does not describe a
live deployment, because none exists.

## What ships today
| Piece | How |
|---|---|
| Backend image | `backend/Dockerfile` (Java 21, non-root user). Flyway runs migrations on start. |
| Frontend image | `frontend/Dockerfile` (Vite build served by nginx; nginx proxies `/api` to the backend so the SameSite=Strict refresh cookie stays same-origin). |
| Local stack | `docker compose --profile app up -d --build` (Postgres, Redis, S3Mock, Mailpit, backend, frontend). |
| CI | `.github/workflows/ci.yml`: backend tests, frontend typecheck, tests and build, then both image builds. |

## Blockers before a public launch
1. **SMS.** The `prod` profile sets `autohive.sms.mode=provider`, and no provider adapter exists, so the backend refuses to start in
   prod on purpose. Implement an `OtpSender` for a real provider (MSG91, Twilio, etc.) or consciously disable phone OTP.
2. **Payments.** `RazorpayGateway` exists but was never run against Razorpay. Test with test-mode keys, check the webhook with
   Razorpay's "send test webhook", then switch to live keys.
3. **Business and legal review.** GST rate, platform fee, refund tiers and the Terms and Privacy pages are placeholders
   (see `docs/business-rules.md`). Rental of vehicles, payments and storing driving-licence data need legal advice for India
   (data protection, insurance, KYC).
4. **Demo data.** Demo listings load only in the `dev` profile. Do not run prod with `dev`.
5. **Object storage.** Local S3Mock enforces no auth or bucket policies. Use real S3 (or compatible) with a public-read prefix for listing images only and a private bucket for licences and RC documents.
6. **Kafka** is provisioned in Compose but unused. Leave it out of production.

## Required configuration (environment variables)
Names are read in `backend/src/main/resources/application.yml`.

| Variable | Notes |
|---|---|
| `SPRING_PROFILES_ACTIVE=prod` | Secure refresh cookie, SMTP mail, no Swagger unless `OPENAPI_ENABLED=true`. |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Managed PostgreSQL 16. Back up before every migration. |
| `JWT_SECRET` | At least 32 bytes, random (`openssl rand -base64 48`). Rotating it signs everyone out. |
| `DATA_ENCRYPTION_KEY` | Required in prod. Encrypts driving-licence numbers (AES-GCM). **Losing it makes stored licence numbers unreadable**, so keep it in a secret manager and back it up separately. |
| `FRONTEND_BASE_URL`, `CORS_ALLOWED_ORIGINS` | The public https origin. |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Rate limiting and OTP store. |
| `STORAGE_*` | Endpoint, region, buckets, keys. `STORAGE_PUBLIC_BASE_URL` is what browsers load images from. |
| `MAIL_MODE=smtp`, `SPRING_MAIL_*`, `MAIL_FROM` | Transactional email. |
| `PAYMENTS_GATEWAY`, `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | Leave `dev` until blocker 2 is done. |
| `BOOTSTRAP_ADMIN_*` | Creates the first admin on start if missing. Use a strong password, then remove these variables. |

## Suggested topology (single region, small scale)
- Frontend: static files from the nginx image, or any CDN/static host. If hosted separately from the API, `/api` must still be served from the same origin (reverse proxy), because the refresh cookie is `SameSite=Strict`.
- Backend: one or more container instances behind a load balancer with TLS termination. The app trusts `X-Forwarded-*` headers (`forward-headers-strategy: framework`), so only expose it through the proxy.
- The booking-expiry scheduler is cleanup only; correctness does not depend on it, so running several instances is safe. Double-booking protection lives in the database.
- Health check: `GET /actuator/health`.
- nginx resolves the `backend` hostname once at start. If your platform replaces backend instances, put a resolver or a load balancer in front instead of relying on that hostname.

## Release checklist
- [ ] CI green on the commit to deploy
- [ ] Database backup taken, migration reviewed (Flyway files are forward-only)
- [ ] Secrets set, none from `.env.example`
- [ ] Smoke test: register, search, reserve, pay (test mode), cancel, partner approve
- [ ] Webhook URL registered with the payment provider and a test event delivered
- [ ] Error tracking and log retention configured (not included in this repository)
