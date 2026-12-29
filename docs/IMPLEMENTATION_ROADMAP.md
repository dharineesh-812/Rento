# Implementation Roadmap — Rento Universal Rental Marketplace v2.0

| Phase | Member A (`suthakaran-a`, Backend) | Member B (`dharineesh-812`, Frontend) | Exit Gate |
| --- | --- | --- | --- |
| **0 Audit** *(current)* | Repo/env/spec audit, recovery plan, Phase 1 plan | Compare UI/requirements | Docs written; no code deleted/changed; explicit approval |
| **1 Foundation** | `gateway-service` (:8080), `auth-service` (:8081), `core-service` (:8082) skeletons, Maven Wrapper, `docker-compose.yml` (`infra` profile on MySQL host port `3307`), isolated schemas (`rento_auth`, `rento_core`), Flyway `V1__baseline.sql`, `/actuator/health` & `/api/v1/health` | React JSX + Vite app shell, `/api` proxy, design tokens | Empty MySQL migrations, startup, health checks, frontend build |
| **2 Identity (R01)** | `rento_auth` schema (`users`, `roles`, `user_roles`, `user_profiles`, `user_addresses`, `refresh_tokens`, `password_reset_tokens`, `verification_requests`, `audit_logs`, `outbox_events`), RS256 JWT (10m) + rotating opaque refresh cookie (7d) + double-submit CSRF, reset, verification, admin moderation | Auth/profile/verification UI & tests | T01, T02 |
| **3 Catalogue (R02)** | Dynamic `categories`, `category_attributes`, `assets`, typed `asset_attribute_values`, `asset_locations`, `asset_images` (MinIO, JPEG/PNG/WebP, re-encode), moderation & lifecycle | Listing wizard, admin moderation forms | T03, T04 |
| **4 Search (R03)** | Unit-safe search filters, MySQL FULLTEXT + indexes, `availability_blocks`, calendar endpoint, `saved_assets` | Explore/detail/saved/calendar pages | T05 |
| **5 Booking (R04)** | Pure `PriceCalculator`, immutable `asset_pricing_rules`, `price_quotes` (10m), `bookings` with `SELECT ... FOR UPDATE` + `READ_COMMITTED`, expiry scheduler, owner actions | Quote calculator, request/approval dashboard | T06, T07, T08 |
| **6 Payment (R05)** | `payment-service` (:8083), `rento_payment` schema, mock provider (Razorpay test optional), webhook verify, idempotency, RabbitMQ outbox/inbox, refunds | Checkout, pending state, payment history | T09, T10 |
| **7 Rental (R06)** | Handover OTP challenge, immutable `usage_records`, `rental_extensions`, `return_inspections`, private evidence | Active rental & return UI | T11, T12, T13 |
| **8 Settlement (R07)** | Double-entry demo ledger, `settlements`, `disputes`, cancellation policy, `reviews` | Earnings, disputes, reviews UI | T14, T15, T16, T17 |
| **9 Communication (R08)** | `notification-service` (:8084), `rento_notification`, SMTP/Mailpit worker, in-booking messaging, metrics APIs | Message feed, alerts, analytics | T18, T19 |
| **10 UX/Admin (R09)** | Audit/security endpoints, integration polish | Accessibility, 5-width responsive checks, admin completion | T20 |
| **11 Optional AI (R10)** | FastAPI (:8000) price baseline/recommendations with 2s timeout fallback | Recommendation display | T21 |
| **12 Release (R11)** | CI, Docker docs, DB backup/restore rehearsal, 10k search latency test | E2E cross-role Playwright demo | T22, T23, T24 |

## Exact Phase 1 Plan (Pending Approval)

1. Confirm whether to remove/archive the old `backend/` monolith now or keep it untouched alongside the new service folders.
2. Add `docker-compose.yml` (`infra` profile) with MySQL `8.4` exposed on host port **`3307`** (avoiding host conflict on `3306`), Redis, RabbitMQ, MinIO, Mailpit, and `infrastructure/mysql/init.sql` creating `rento_auth`, `rento_core`, `rento_payment`, `rento_notification` with least-privilege users.
3. Scaffold `gateway-service` (:8080), `auth-service` (:8081), and `core-service` (:8082) with pinned Spring Boot `3.4.3` + Spring Cloud `2024.0.x`, Maven Wrapper (`mvnw.cmd`), `V1__baseline.sql` per DB, unified v2 error shape (`code`, `message`, `status`, `traceId`, `fieldErrors`), and health endpoints.
4. Add `.env.example` keys for all v2 variables (placeholders only).
5. Generate ignored `local-keys/private.pem` & `public.pem` helper script (using Git's OpenSSL or Java JCA).
6. Verify empty-database Flyway migrations on MySQL 8.4, unit/health tests, Gateway routing, and write `docs/phases/PHASE_1_REPORT.md`.
