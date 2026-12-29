# Specification Review — Rento Universal Rental Marketplace v2.0

**Date:** 2026-12-29  
**Supersedes:** `Rento_Blueprint.pdf` v1.0 (home-rental-only, currently in `docs/blueprint.md` — not overwritten yet pending owner approval).

## 1. Non-negotiable Product Shift

| Dimension | Old Blueprint (v1.0) | New Blueprint (v2.0) |
| --- | --- | --- |
| Product | Residential home-rental platform | **Universal Peer-to-Peer Rental Marketplace** (properties are only one dynamic category) |
| Architecture | Single Spring Boot monolith (`backend/`) | **Microservices**: `gateway-service` (:8080), `auth-service` (:8081), `core-service` (:8082), `payment-service` (:8083), `notification-service` (:8084), optional `ai-service` (:8000) |
| Databases | Single MySQL schema | Separate MySQL 8.4 schemas & credentials: `rento_auth`, `rento_core`, `rento_payment`, `rento_notification` (no cross-schema joins/FKs) |
| Roles | `TENANT`, `OWNER`, `ADMIN` | **`USER` and `ADMIN` only**; same `USER` can both rent and list. `owner_verification` is a profile flag (`UNVERIFIED`/`PENDING`/`VERIFIED`/`REJECTED`), not a role |
| Entity IDs | `BIGINT AUTO_INCREMENT` | **`UUID CHAR(36)`** generated in application |
| Money / Rates / Qty | `DECIMAL(10,2)` | Money `DECIMAL(19,2)`, rates `DECIMAL(19,4)`, quantities `DECIMAL(14,3)`, INR, `BigDecimal` only, JSON strings |
| Timestamps | `TIMESTAMP(6)` | **`DATETIME(6)` UTC** |
| Auth | HS256 JWT in `HttpOnly` cookie | **RS256 JWT** (10 min, in-memory) + **opaque 256-bit rotating refresh cookie** (`HttpOnly`, 7 days, SHA-256 hash stored, reuse revokes family) + double-submit CSRF cookie |
| Storage | Local filesystem (`./uploads`) | **MinIO** private objects, JPEG/PNG/WebP 5 MiB max, 8/asset, decode/re-encode & strip metadata |
| Messaging / Events | None | **RabbitMQ** topic exchange `rento.events` with transactional outbox + idempotent inbox |
| Frontend | React + **TypeScript** + Vite | React **JavaScript (JSX)** + Vite + React Router + TanStack Query + RHF + Zod + Tailwind |
| Payments | Simple simulated schedule | Mock provider default (Razorpay test mode optional), double-entry demo ledger, top-up/refund reconciliation |
| Lifecycle | `rental_requests` → `leases` | `price_quotes` (10 min, immutable snapshot) → `bookings` (holds, extensions, handover OTP, usage, return inspection, disputes, settlement) |

## 2. Existing Repository Module Classification (`REUSE` / `REFACTOR` / `REPLACE`)

| Existing Path / Module | Classification | Rationale |
| --- | --- | --- |
| `backend/src/main/java/com/rento/api/error/*` | **REUSE / REFACTOR** | Unified error shape matches closely; extend `ApiError` with `status`, `traceId`, and `List<FieldError>` (`{field, message}`) |
| `backend/src/main/java/com/rento/api/PageResponse.java` | **REUSE** | Exact `{items, page, size, totalElements, totalPages}` contract |
| `backend/src/main/java/com/rento/api/health/HealthController.java` | **REUSE** | Copy into each service + gateway |
| `backend/src/main/java/com/rento/config/OpenApiConfig.java` | **REUSE** | Reuse per service |
| `backend/src/main/java/com/rento/auth/LoginRateLimiter.java` | **REFACTOR** | Move to `auth-service`; enforce 5/min/account+IP (and Redis-backed if multi-instance) |
| `backend/src/main/java/com/rento/auth/*`, `user/*`, `AdminSeedRunner.java`, `SecurityConfig.java` | **REFACTOR** | Good baseline patterns (BCrypt, CSRF, cookies, filter); must switch to **RS256 JWT + opaque rotating refresh tokens + UUID IDs + `USER`/`ADMIN` roles + `user_profiles` / `owner_verification`** inside `auth-service` |
| `backend/src/main/java/com/rento/property/PropertyImageStorage.java` | **REFACTOR** | Magic-byte validation & UUID naming logic reusable; upgrade to WebP support, decode/re-encode metadata stripping, and **MinIO** object storage |
| `backend/src/main/java/com/rento/property/*` (all other 16 files) | **REPLACE** | Hardcoded residential property schema (`bedrooms`, `monthlyRent`, `APARTMENT/HOUSE/VILLA/STUDIO/PG`) |
| `backend/src/main/java/com/rento/favourite/*` (5 files) | **REFACTOR** | Composite-key favourite pattern reusable as `saved_assets` (`user_id`, `asset_id` UUID) in `core-service` |
| `backend/src/main/resources/db/migration/V1..V4` | **REPLACE (via fresh service schemas)** | v1 monolith DB migrations are **not** compatible with `rento_auth` / `rento_core` / `rento_payment` / `rento_notification` UUID schemas. Leave old `backend/` untouched until approved; create new per-service `V1__baseline.sql` migrations |
| `backend/src/test/resources/docker-java.properties` | **REUSE** | Fixes Testcontainers `1.20.x` with Docker Engine `29.8.0` (`api.version=1.44`) |
| `backend/src/test/java/com/rento/property/*` | **REPLACE** | Written against old property/monolith API |
| `backend/src/test/java/com/rento/auth/AuthIntegrationTest.java` | **REFACTOR** | Rewrite for RS256 + refresh rotation/reuse + `USER`/`ADMIN` |
| `frontend/` | **NONE YET** | To be built by Member B (`dharineesh-812`) in React **JavaScript (JSX)** |

## 3. Contradictions & Unresolved Assumptions Found in v2.0 Blueprint

1. **Java version mismatch:** Blueprint specifies **Java 21**. This PC currently has **JDK `25.0.5.1`** (`JAVA_HOME` unset). Bytecode compiles with `--release 21`, and Maven Wrapper (`mvnw.cmd`) should be added to every service.
2. **Database port conflict:** Local PC already has a process listening on port **`3306`** (PID `6848`). Blueprint Section 3.2 specifies using Docker host port **`3307`** in that case.
3. **Old `docs/blueprint.md` & `backend/` monolith:** Still live on `main` (`1132e3b`) and `suthakaran-a` (`27f4ff5`). Per Phase 0 rules, nothing has been deleted yet — requires explicit approval to archive or remove `backend/` once new service modules replace it.
4. **Repository visibility:** `dharineesh-812/Rento` is currently **Public**, so old residential-property commits remain visible in Git history unless switched to Private or history is rewritten with team coordination.
5. **Spring Boot / Spring Cloud version pinning:** Need to verify and pin the exact compatible Spring Boot + Spring Cloud BOM versions before Phase 1 (e.g., Spring Boot `3.4.3` + Spring Cloud `2024.0.x`).
6. **OpenSSL availability:** `openssl` is not on global Windows `PATH` (need to check Git Bash bundled OpenSSL or use Java `KeyPairGenerator` script for generating `local-keys/private.pem` & `public.pem`).
7. **Old vs. new frontend language:** v1.0 said TypeScript; v2.0 explicitly mandates **React JavaScript (JSX)**. Confirm `dharineesh-812` builds `/frontend` in JSX.
8. **Password rules:** v2.0 requires **12–72 UTF-8 bytes** (passphrases allowed), stricter than v1.0's 8 chars with regex complexity.
9. **Testcontainers MySQL version warning:** Flyway in Spring Boot 3.4.3 logs a non-fatal warning on MySQL 8.4 (newer than tested 8.1); verify clean compatibility in Phase 1.
10. **Team split:** Blueprint puts all backend microservices under Member A (`suthakaran-a`) and React frontend under Member B (`dharineesh-812`). Confirm whether Member A also sets up `docker-compose.yml` + `infrastructure/` in Phase 1.
