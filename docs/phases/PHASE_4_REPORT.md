# Phase 4 Report — Search, Availability & Favorites / R03 (Rento v2.0, `core-service`)

* **Status:** **PASS** *(backend scope; `/frontend` React JSX handled by Member B `dharineesh-812`)*
* **Date:** 2027-01-01
* **Branch:** `suthakaran-a` (not committed or pushed)
* **Requirements / Tests:** R03 / T05

## Scope Delivered

- Added Flyway migration `core-service/src/main/resources/db/migration/V3__create_search_availability_favorites.sql` (`V1` and `V2` untouched):
  - `availability_blocks` (`id`, `asset_id`, `start_at`, `end_at`, `reason`, `kind`, `CHECK (end_at > start_at)`, index `(asset_id, start_at, end_at)`).
  - `saved_assets` (`user_id`, `asset_id` composite PK, FK → `assets(id)`).
- Implemented `SearchService` & `SearchController`:
  - `GET /api/v1/assets` — Public search over `PUBLISHED` assets only: `keyword`, `categoryId`, `city`, `condition`, `startAt`/`endAt` availability exclusion, bounded pagination (`1..100`), deterministic `id` tiebreak. Enforces `unit` required whenever `minRate`/`maxRate` or `PRICE_ASC`/`PRICE_DESC` sort is requested (`400 UNIT_REQUIRED`).
  - `GET /api/v1/assets/{id}/availability` — Public availability calendar (max 90 days) returning `{startAt, endAt, kind}` **without** user identities or private block reasons.
  - `POST /api/v1/assets/{id}/availability-blocks` & `DELETE /api/v1/assets/{id}/availability-blocks/{blockId}` — Owner only (`403` otherwise).
  - `PUT /api/v1/assets/{id}/favorite`, `DELETE /api/v1/assets/{id}/favorite`, `GET /api/v1/assets/favorites` — Authenticated, idempotent, scoped strictly to self, `PUBLISHED` assets only.
- Added `SearchIntegrationTest` (T05) and updated `CoreBaselineIntegrationTest` to expect schema version `3`.

## Commands Run and Results

| Command | Result |
| --- | --- |
| `core-service`: `mvn test -B` | **BUILD SUCCESS** — `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0` (`CoreBaselineIntegrationTest` 1/1, `CatalogueIntegrationTest` 2/2, `SearchIntegrationTest` **T05** 1/1 on MySQL 8.4.13) |
| `core-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/core-service-0.0.1-SNAPSHOT.jar` |

## Security Checks

- Search strictly returns `PUBLISHED` assets only and omits private `pickupAddress`.
- Public availability calendar hides owner block reasons and user identities.
- Only the asset owner can create or delete availability blocks (`403` for other users).
- Favorites are strictly scoped to the authenticated JWT subject; unpublished assets cannot be saved (`404`).
- Rate filtering/sorting rejects missing `unit` so unrelated pricing units are never compared.
- No commits, pushes, or merges performed.

## Next Phase Readiness

**Ready for Phase 5 — Booking & Pricing (R04)** in `core-service` (`PriceCalculator`, immutable `asset_pricing_rules`, `price_quotes` 10-min snapshot, `bookings` with `SELECT ... FOR UPDATE` + `READ_COMMITTED` + adjacency + hold expiry).
