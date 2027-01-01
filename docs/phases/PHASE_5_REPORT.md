# Phase 5 Report — Booking & Pricing Engine / R04 (Rento v2.0, `core-service`)

* **Status:** **PASS** *(backend scope; `/frontend` React JSX handled by Member B `dharineesh-812`)*
* **Date:** 2027-01-01
* **Branch:** `suthakaran-a` (not committed or pushed)
* **Requirements / Tests:** R04 / T06, T07, T08

## Scope Delivered

- Added Flyway migration `core-service/src/main/resources/db/migration/V4__create_pricing_and_bookings.sql` (`V1`–`V3` untouched):
  - `asset_pricing_rules` (immutable versioned per asset, unique `(asset_id, rule_version)`, `DECIMAL(19,4)` rates, `DECIMAL(19,2)` money, `DECIMAL(14,3)` qty) + FK from `assets.current_pricing_rule_id`.
  - `price_quotes` (10-min expiry, single-use `used_at`, immutable `snapshot` & `breakdown` JSON).
  - `bookings` (unique `quote_id`, `CHECK (owner_id <> renter_id)`, `CHECK (end_at > start_at)`, indexed on `(asset_id, status, start_at, end_at)`).
  - `booking_status_history` (append-only audit trail).
- Implemented pure deterministic `PriceCalculator` (zero floating point, `BigDecimal` `HALF_UP` rounding, `Asia/Kolkata` calendar-month clamping, grace period & late hourly fee, hybrid usage allowance, discount bps, 10% platform commission).
- Implemented `BookingService` & `BookingController`:
  - `POST /api/v1/assets/{id}/pricing` (owner creates immutable rule version).
  - `POST /api/v1/quotes` (10-min snapshot, no hold; blocks own asset & start < 15 min).
  - `POST /api/v1/bookings` (locks asset row via `PESSIMISTIC_WRITE` under `READ_COMMITTED`, expires stale holds, checks half-open `[startAt, endAt)` overlap so adjacent bookings succeed, marks quote used).
  - `GET /api/v1/bookings?context=RENTER|OWNER`, `GET /api/v1/bookings/{id}`.
  - `POST /api/v1/bookings/{id}/approve`, `/reject`, `/cancel`.
- Added `PriceCalculatorUnitTest` (T08) and `BookingIntegrationTest` (T06 concurrency + adjacency, T07 own-asset / single-use quote / approval) and updated `CoreBaselineIntegrationTest` to expect schema version `4`.

## Commands Run and Results

| Command | Result |
| --- | --- |
| `core-service`: `mvn test -B` | **BUILD SUCCESS** — `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0` (`PriceCalculatorUnitTest` 4/4, `BookingIntegrationTest` 2/2, `CatalogueIntegrationTest` 2/2, `SearchIntegrationTest` 1/1, `CoreBaselineIntegrationTest` 1/1 on MySQL 8.4.13) |
| `core-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/core-service-0.0.1-SNAPSHOT.jar` |

## Security & Concurrency Checks

- Two concurrent booking requests for the same interval produce exactly `[201, 409]` via `SELECT ... FOR UPDATE` + `READ_COMMITTED`.
- Adjacent half-open interval `[end, end+1d)` succeeds without conflict.
- Owner cannot book own asset (`422`); single-use quote cannot be reused (`409`); non-participants get `404`/`403`.
- No commits, pushes, or merges performed for Phase 5.

## Next Phase Readiness

**Ready for Phase 6 — Payment Service (R05)** (`payment-service` :8083, `rento_payment` schema, mock provider, webhook verification, idempotent orders, refunds, outbox/inbox).
