# Phase 6 Report — Payment Service / R05 (Rento v2.0, `payment-service`)

* **Status:** **PASS** *(backend scope; `/frontend` React JSX handled by Member B `dharineesh-812`)*
* **Date:** 2027-01-01
* **Branch:** `suthakaran-a` (not committed or pushed)
* **Requirements / Tests:** R05 / T09, T10

## Scope Delivered

- Scaffolded `payment-service` (:8083) and added Gateway route for `/api/v1/payments/**`, `/api/v1/admin/payments/**`, `/api/v1/earnings/**`.
- Added Flyway migrations `V1__baseline.sql` and `V2__create_payment_schema.sql` (`rento_payment` per Section 10.5):
  - `payment_orders`, `payment_transactions`, `webhook_events`, `refunds`, `settlements`, `ledger_batches` (append-only), `ledger_entries` (append-only, `CHECK amount > 0`), `idempotency_keys`, `outbox_events`.
- Implemented RS256 public-key JWT verification (`Rs256JwtVerifier`, `BearerJwtFilter`, `SecurityConfig`).
- Implemented `PaymentService` & `PaymentController`:
  - `POST /api/v1/payments/orders` — requires `Idempotency-Key`; replays original order on same key + body; returns `409 IDEMPOTENCY_CONFLICT` on same key + altered body.
  - `GET /api/v1/payments/orders/{id}` — payer or `ADMIN` only (`404` otherwise).
  - `POST /api/v1/payments/orders/{id}/mock-result` — dev/test payer simulation generating a signed webhook event.
  - `POST /api/v1/payments/webhooks/{provider}` — verifies HMAC-SHA256 signature (`401 INVALID_SIGNATURE`), quarantines amount/currency mismatches without capturing, deduplicates via durable `webhook_events`, writes balanced double-entry ledger (`Dr SIMULATED_CLEARING` / `Cr CUSTOMER_FUNDS_LIABILITY`), and emits `PaymentVerified` outbox event.
  - `GET /api/v1/payments/history` — paginated payer history.
- Added `PaymentIntegrationTest` (T09 & T10) against empty MySQL 8.4 Testcontainers.

## Commands Run and Results

| Command | Result |
| --- | --- |
| `payment-service`: `mvn test -B` | **BUILD SUCCESS** — `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0` (`PaymentIntegrationTest` T09 & T10 on MySQL 8.4.13) |
| `payment-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/payment-service-0.0.1-SNAPSHOT.jar` |

## Security Checks

- Constant-time HMAC-SHA256 webhook signature verification; invalid signatures return `401`.
- Mismatched amount or currency webhooks are quarantined without marking order `SUCCEEDED`.
- Double-entry ledger invariant verified: `sum(DEBIT) == sum(CREDIT) == 2000.00`.
- Duplicate webhook events and repeated idempotency keys never double-charge or duplicate ledger batches.
- No commits, pushes, or merges performed.

## Next Phase Readiness

**Ready for Phase 7 — Rental Execution (R06)** in `core-service` (handover OTP challenge, immutable `usage_records`, `rental_extensions`, `return_inspections`).
