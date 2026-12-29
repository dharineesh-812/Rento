# Phase 1 Report: Accounts / R1 (Backend Scope)

**Branch:** `suthakaran-a` (branched from `main` at `d885d40`)  
**Scope:** Backend only (`/frontend` is handled separately by `dharineesh-812`).

## Scope delivered

- Added `users` table via Flyway migration `V2__create_users.sql` (`id`, `name`, `email` unique, `password_hash`, `role`, `status`, UTC `created_at` / `updated_at`, check constraints on `role` and `status`). `V1__baseline.sql` was not modified.
- Added `User`, `UserRole` (`TENANT`, `OWNER`, `ADMIN`), `UserStatus` (`ACTIVE`, `SUSPENDED`), and `UserRepository`.
- Implemented BCrypt password hashing, JWT generation/validation (`jjwt` `0.12.6`), HttpOnly cookie authentication (`SameSite=Lax`, configurable `COOKIE_SECURE`), and `JwtAuthenticationFilter` (rejects suspended accounts).
- Implemented CSRF protection (`CookieCsrfTokenRepository.withHttpOnlyFalse()`), JSON `ApiError` responses for HTTP `401` and `403`, and role-protected `/api/v1/admin/**` (`ROLE_ADMIN`).
- Implemented idempotent admin seed runner (`AdminSeedRunner`) driven by `ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`.
- Implemented in-memory login rate limiter (`LoginRateLimiter`) returning HTTP `429 TOO_MANY_REQUESTS`.
- Implemented `POST /api/v1/auth/register` (allows only `TENANT` or `OWNER`), `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`, and `GET /api/v1/auth/me`.
- Added `ApiException` and updated `GlobalExceptionHandler` to emit unified `{ code, message, fieldErrors }` errors.
- Added comprehensive integration tests (`AuthIntegrationTest`) against empty MySQL 8.4 Testcontainers and updated `HealthControllerTest` and `FlywayBaselineIntegrationTest`.

## Files and migrations changed

- Added:
  - `backend/src/main/resources/db/migration/V2__create_users.sql`
  - `backend/src/main/java/com/rento/api/error/ApiException.java`
  - `backend/src/main/java/com/rento/user/UserRole.java`
  - `backend/src/main/java/com/rento/user/UserStatus.java`
  - `backend/src/main/java/com/rento/user/User.java`
  - `backend/src/main/java/com/rento/user/UserRepository.java`
  - `backend/src/main/java/com/rento/config/AdminSeedRunner.java`
  - `backend/src/main/java/com/rento/auth/AuthenticatedUser.java`
  - `backend/src/main/java/com/rento/auth/JwtService.java`
  - `backend/src/main/java/com/rento/auth/LoginRateLimiter.java`
  - `backend/src/main/java/com/rento/auth/JwtAuthenticationFilter.java`
  - `backend/src/main/java/com/rento/auth/RegisterRequest.java`
  - `backend/src/main/java/com/rento/auth/LoginRequest.java`
  - `backend/src/main/java/com/rento/auth/UserResponse.java`
  - `backend/src/main/java/com/rento/auth/AuthService.java`
  - `backend/src/main/java/com/rento/auth/AuthController.java`
  - `backend/src/test/java/com/rento/auth/AuthIntegrationTest.java`
  - `docs/reports/phase-1.md`
- Modified:
  - `backend/pom.xml` (added `jjwt-api`, `jjwt-impl`, `jjwt-jackson` `0.12.6`)
  - `backend/src/main/resources/application.yml` (added JWT, rate-limit, and admin-seed env config)
  - `backend/src/main/java/com/rento/api/error/GlobalExceptionHandler.java` (handles `ApiException`)
  - `backend/src/main/java/com/rento/config/SecurityConfig.java` (added `PasswordEncoder`, `JwtAuthenticationFilter`, JSON 401/403 handlers, public auth routes, `/api/v1/admin/**` role guard)
  - `backend/src/test/java/com/rento/api/health/HealthControllerTest.java`
  - `backend/src/test/java/com/rento/FlywayBaselineIntegrationTest.java` (expects schema version `2`)
  - `.env.example` (added placeholder JWT, rate-limit, and admin-seed vars)
  - `docs/traceability.md`
- Migrations added: `V2__create_users.sql` (`V1__baseline.sql` untouched).

## API changes

- `POST /api/v1/auth/register` — Public (CSRF protected). Creates `TENANT` or `OWNER`, sets HttpOnly JWT cookie, returns `201 Created`. Rejects `ADMIN` role (`400`), weak password (`400`), duplicate email (`409`).
- `POST /api/v1/auth/login` — Public (CSRF protected, rate-limited). Verifies BCrypt password and `ACTIVE` status, sets HttpOnly JWT cookie, returns `200 OK`. Invalid credentials return `401`, suspended returns `403`, rate limit exceeded returns `429`.
- `POST /api/v1/auth/logout` — Public (CSRF protected). Clears HttpOnly JWT cookie, returns `204 No Content`.
- `GET /api/v1/auth/me` — Authenticated. Returns current user profile (`id`, `name`, `email`, `role`, `status`, `createdAt`) without `passwordHash`.

## Commands run and results

| Command | Result |
| --- | --- |
| `mvn test -B` (Java 25, Maven 3.9.9, Docker 29.8.0) | **Passed** — `Tests run: 11, Failures: 0, Errors: 0, Skipped: 0` |
| ↳ `GlobalExceptionHandlerTest` | 3 passed, 0 failed |
| ↳ `HealthControllerTest` | 2 passed, 0 failed |
| ↳ `AuthIntegrationTest` (MySQL 8.4 Testcontainers) | 5 passed, 0 failed |
| ↳ `FlywayBaselineIntegrationTest` (MySQL 8.4 Testcontainers) | 1 passed, 0 failed (migrated empty DB to v2) |
| `mvn package -DskipTests -B` | **Passed** — `BUILD SUCCESS` (`target/rento-backend-0.0.1-SNAPSHOT.jar`) |

## Security checks

- Passwords stored as BCrypt hashes only; `passwordHash` is never serialized in responses.
- JWT stored in an `HttpOnly`, `SameSite=Lax` cookie (`COOKIE_SECURE` configurable for HTTPS production).
- CSRF protection enabled via `CookieCsrfTokenRepository.withHttpOnlyFalse()`; missing CSRF returns HTTP `403` JSON `ApiError`.
- Registration strictly blocks `ADMIN` role; first admin is seeded from environment variables only.
- Unauthenticated protected requests return HTTP `401`; non-admin requests to `/api/v1/admin/**` return HTTP `403`.
- Login endpoint is rate-limited per IP + email (`429 TOO_MANY_REQUESTS`).
- Suspended accounts are blocked at login and on subsequent cookie-authenticated requests.
- No commits, pushes, or merges performed.

## Unresolved issues

- `LoginRateLimiter` is in-memory (single-instance). In multi-instance production deployments, replace with a shared store (e.g., Redis) if needed.
- `JWT_SECRET` must be set to a strong random secret (>= 32 bytes) in production `.env`; otherwise an ephemeral random key is generated per process start (with warning log).
- Frontend integration for auth endpoints is handled separately by `dharineesh-812`.

## Can Phase 2 start?

**Yes (backend scope)** — once you approve Phase 1 (and confirm whether to commit/push `suthakaran-a`).
