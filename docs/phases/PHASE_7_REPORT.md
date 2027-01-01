# Phase 7 Report — Rental Execution / R06 (Rento v2.0, `core-service`)

* **Status:** **PASS** *(backend scope; `/frontend` React JSX handled by Member B `dharineesh-812`)*
* **Date:** 2027-01-01
* **Branch:** `suthakaran-a` (not committed or pushed)
* **Requirements / Tests:** R06 / T11, T12, T13

## Scope Delivered

- Added Flyway migration `core-service/src/main/resources/db/migration/V5__create_rental_execution_schema.sql` (`V1`–`V4` untouched):
  - `handovers`, `handover_challenges` (SHA-256 salted OTP hash, 10m expiry, max 5 attempts), `usage_records` (immutable, `DECIMAL(14,3)`), `rental_extensions` (`CHECK new_end > old_end`), `return_inspections`.
- Implemented `RentalExecutionService` & `RentalExecutionController`:
  - `POST /api/v1/rentals/{bookingId}/handover`, `/handover/acknowledge`, `/handover/otp`, `/handover/verify` (atomic `ACTIVE` transition once; wrong/unacknowledged/double OTP rejected; failed attempts committed via `noRollbackFor = ApiException.class`).
  - `POST /api/v1/rentals/{bookingId}/usage`, `/usage/{recordId}/decision` (rejects decreasing readings `422 DECREASING_READING`; other participant accepts/rejects).
  - `POST /api/v1/bookings/{bookingId}/extensions` (asset row lock under `READ_COMMITTED`, single open extension, overlap check, recalculates additional due via `PriceCalculator`).
  - `POST /api/v1/rentals/{bookingId}/return-request`, `/inspection`, `/physical-return/ack` (`INSPECTION_PENDING`).
- Added `RentalExecutionIntegrationTest` (T11, T12, T13) and updated `CoreBaselineIntegrationTest` to expect schema version `5`.

## Commands Run and Results

| Command | Result |
| --- | --- |
| `core-service`: `mvn test -B` | **BUILD SUCCESS** — `Tests run: 11, Failures: 0, Errors: 0, Skipped: 0` (`CoreBaselineIntegrationTest` 1/1, `CatalogueIntegrationTest` 2/2, `SearchIntegrationTest` 1/1, `PriceCalculatorUnitTest` 4/4, `BookingIntegrationTest` 2/2, `RentalExecutionIntegrationTest` **T11–T13** 1/1 on MySQL 8.4.13) |
| `core-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/core-service-0.0.1-SNAPSHOT.jar` |

## Security Checks

- 6-digit `SecureRandom` OTP is never logged and stored only as `SHA-256(salt + ":" + otp)`.
- Two-party acknowledgement required before OTP verification; max 5 attempts committed safely.
- Only the opposite participant can accept/reject usage readings.
- No commits, pushes, or merges performed.

## Next Phase Readiness

**Ready for Phase 8 — Settlement, Disputes & Reviews (R07)** (final MVP core phase!).
