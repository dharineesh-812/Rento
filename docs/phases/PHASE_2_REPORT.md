# Phase 2 Report — Identity / R01 (Rento v2.0, `auth-service`)

* **Status:** **PASS** *(backend scope; `/frontend` React JSX handled by Member B `dharineesh-812`)*
* **Date:** 2026-12-29
* **Branch:** `suthakaran-a` (not committed or pushed)
* **Requirements / Tests:** R01 / T01, T02

## Scope Delivered

- Added Flyway migration `auth-service/src/main/resources/db/migration/V2__create_identity_schema.sql` (`V1__baseline.sql` untouched) matching Section 10.3:
  - `users`, `roles` (seeded `USER`, `ADMIN`), `user_roles`, `user_profiles` (`owner_verification` flag), `user_addresses`, `refresh_tokens`, `password_reset_tokens`, `verification_requests`, `audit_logs` (append-only), `outbox_events`.
  - Application-generated UUID `CHAR(36)` IDs (`utf8mb4_bin`), UTC `DATETIME(6)`, optimistic `@Version BIGINT DEFAULT 0`.
- Implemented **RS256 JWT** access tokens (`Rs256JwtService`, 10-min TTL, `sub`/`roles`/`iss`/`aud`/`iat`/`exp`/`jti`).
- Implemented **256-bit opaque rotating refresh token** (`HttpOnly`, `SameSite=Lax`, `Path=/api/v1/auth`, 7-day TTL, only SHA-256 hash stored) with **reuse detection that revokes the entire `family_id`**.
- Implemented **double-submit CSRF cookie** (`XSRF-TOKEN` non-HttpOnly + `X-CSRF-TOKEN` header) and **same-origin `Origin` check** on `/refresh` and `/logout`.
- Implemented `BearerJwtAuthenticationFilter` that checks **live `ACTIVE` user status** on every protected request (suspended users lose access immediately even with an unexpired JWT).
- Implemented login rate limit (`5/min/account+IP` → `429`), generic `202` password reset flow (revokes all sessions on reset), profile/address CRUD with optimistic `version` check, synthetic owner verification workflow, admin user suspension/verification decisions (with `audit_logs` + `outbox_events`), and token-protected internal endpoint `GET /internal/users/{id}/status`.

## Bug Caught & Fixed During Verification

- Initial T02 run caught that `IdentityService.refresh()` threw `ApiException` on refresh-token reuse, causing Spring's default `@Transactional` rollback to undo `revokeFamily(...)`. Fixed with `@Transactional(noRollbackFor = ApiException.class)` so family revocation commits immediately before returning `401 REFRESH_REUSED`.

## Commands Run and Results

| Command | Result |
| --- | --- |
| `auth-service`: `mvn test -B` (first run) | Failed 1/3 — caught rollback of `revokeFamily` on `REFRESH_REUSED` |
| `auth-service`: `mvn test -B` (after fix) | **BUILD SUCCESS** — `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (`AuthBaselineIntegrationTest` 1/1, `IdentityIntegrationTest` 2/2: T01 & T02) |
| `auth-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/auth-service-0.0.1-SNAPSHOT.jar` |

## Security Checks

- Passwords validated 12–72 UTF-8 bytes (passphrases supported), stored as BCrypt hashes only.
- RS256 private key loaded from `JWT_PRIVATE_KEY_PATH` (ephemeral fallback in dev/test only).
- Registration grants `USER` only; `ADMIN` seeded strictly from env vars.
- Refresh token reuse revokes the entire session family; suspension revokes all families and blocks live Bearer JWTs immediately.
- Internal `/internal/users/{id}/status` requires valid `X-Internal-Service-Token`.
- No commits, pushes, or merges performed.

## Next Phase Readiness

**Ready for Phase 3 — Catalogue (R02)** in `core-service` (dynamic categories, typed EAV attributes, multi-category assets, moderation lifecycle, image validation/storage).
