# AutoHive

Automotive marketplace for India: buy pre-owned cars, sell your car, rent self-drive cars. One account for all three.

**Status: Milestones 0 and 1 complete** (repository, tooling, authentication, user management). Buy, sell and rent
features arrive in later milestones. See [docs/06-roadmap.md](docs/06-roadmap.md).

| Area | Choice |
|---|---|
| Backend | Java 21, Spring Boot 3.4, Spring Security (JWT), Spring Data JPA, Flyway, PostgreSQL, Redis |
| Frontend | React 18, TypeScript, Vite, Tailwind CSS 4, React Router, TanStack Query, Zustand, React Hook Form, Zod |
| Local infra | Docker or Podman Compose: PostgreSQL, Redis, S3Mock (S3-compatible), Mailpit (email sink), optional Kafka |
| Docs | [docs/](docs/): PRD, architecture, database, API, frontend, roadmap, [business rules](docs/business-rules.md) |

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
| Payments | Not implemented yet (Milestone 5). Will ship with a labelled development adapter and a Razorpay-ready interface. | |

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

## Tests

```bash
# Backend: unit + integration tests against a real PostgreSQL started by Testcontainers (needs Docker)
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

Catalogue, search, listings, rentals, payments, notifications, admin UI, AI features, Kafka consumers, production SMS and
payment adapters, deployment docs. Terms and privacy pages are placeholders pending legal review.
