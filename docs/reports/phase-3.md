# Phase 3 Report: Search / R3 (Backend Scope)

**Branch:** `suthakaran-a` (synced with `main` at `1132e3b`)  
**Scope:** Backend only (`/frontend` is handled separately by `dharineesh-812`).

## Scope delivered

- Added Flyway migration `V4__search_indexes_and_favourites.sql` (`V1`, `V2`, `V3` untouched):
  - Search indexes on `properties`: `idx_properties_search (status, city, type, bedrooms, monthly_rent)`, `idx_properties_status_rent (status, monthly_rent)`, and `idx_properties_status_created (status, created_at)`.
  - `favourites` table with composite PK `(user_id, property_id)` and cascading FKs to `users(id)` and `properties(id)`.
- Added `PropertySearchCriteria` and `PropertySpecifications` using JPA `Specification` (case-insensitive `city`, exact `type`, exact `bedrooms`, inclusive `minRent`/`maxRent`).
- Updated `PropertyRepository` to extend `JpaSpecificationExecutor<Property>`.
- Updated `PropertyService` and `PropertyController` (`GET /api/v1/properties`) with combined filters, safe whitelisted sorting (`createdAt`, `monthlyRent`, `bedrooms`), bounded pagination (max size `50`), and `minRent > maxRent` validation (`400 INVALID_FILTER`).
- Added favourites module: `FavouriteId`, `Favourite`, `FavouriteRepository`, `FavouriteService`, `FavouriteController`:
  - `PUT /api/v1/favourites/{propertyId}` (idempotent save of `PUBLISHED` property only; `404` otherwise).
  - `DELETE /api/v1/favourites/{propertyId}` (idempotent remove, `204`).
  - `GET /api/v1/favourites` (paginated list of caller's saved `PUBLISHED` properties).
- Added `SearchAndFavouritesIntegrationTest` against empty MySQL 8.4 Testcontainers and updated `FlywayBaselineIntegrationTest` to expect schema version `4`.

## Files and migrations changed

- Added:
  - `backend/src/main/resources/db/migration/V4__search_indexes_and_favourites.sql`
  - `backend/src/main/java/com/rento/property/PropertySearchCriteria.java`
  - `backend/src/main/java/com/rento/property/PropertySpecifications.java`
  - `backend/src/main/java/com/rento/favourite/FavouriteId.java`
  - `backend/src/main/java/com/rento/favourite/Favourite.java`
  - `backend/src/main/java/com/rento/favourite/FavouriteRepository.java`
  - `backend/src/main/java/com/rento/favourite/FavouriteService.java`
  - `backend/src/main/java/com/rento/favourite/FavouriteController.java`
  - `backend/src/test/java/com/rento/property/SearchAndFavouritesIntegrationTest.java`
  - `docs/reports/phase-3.md`
- Modified:
  - `backend/src/main/java/com/rento/property/PropertyRepository.java`
  - `backend/src/main/java/com/rento/property/PropertyService.java`
  - `backend/src/main/java/com/rento/property/PropertyController.java`
  - `backend/src/test/java/com/rento/FlywayBaselineIntegrationTest.java` (expects schema version `4`)
  - `docs/traceability.md`
- Migrations added: `V4__search_indexes_and_favourites.sql` (`V1`–`V3` untouched).

## API changes

- `GET /api/v1/properties` — Added optional query params `city`, `type`, `bedrooms`, `minRent`, `maxRent`, and whitelisted `sort` (`createdAt`, `monthlyRent`, `bedrooms`). Public/tenant results remain strictly `PUBLISHED` only.
- `PUT /api/v1/favourites/{propertyId}` — Authenticated (CSRF protected). Idempotently saves a `PUBLISHED` property (`204 No Content`, `404` if missing or unpublished).
- `DELETE /api/v1/favourites/{propertyId}` — Authenticated (CSRF protected). Idempotently removes a favourite (`204 No Content`).
- `GET /api/v1/favourites` — Authenticated. Returns paginated `PUBLISHED` favourites for the current user.

## Commands run and results

| Command | Result |
| --- | --- |
| `mvn test -B` (Java 25, Maven 3.9.9, Docker 29.8.0) | **Passed** — `Tests run: 16, Failures: 0, Errors: 0, Skipped: 0` |
| ↳ `GlobalExceptionHandlerTest` | 3 passed |
| ↳ `HealthControllerTest` | 2 passed |
| ↳ `AuthIntegrationTest` (MySQL 8.4) | 5 passed |
| ↳ `FlywayBaselineIntegrationTest` (MySQL 8.4) | 1 passed (empty DB migrated to v4) |
| ↳ `PropertyIntegrationTest` (MySQL 8.4) | 2 passed |
| ↳ `SearchAndFavouritesIntegrationTest` (MySQL 8.4) | 3 passed (indexes verified, combined filters/sort/pagination/empty results, idempotent favourites) |
| `mvn package -DskipTests -B` | **Passed** — `BUILD SUCCESS` (`target/rento-backend-0.0.1-SNAPSHOT.jar`) |

## Security checks

- Sort fields are strictly whitelisted to prevent unexpected property-path injection.
- Page size capped at `50` to prevent unbounded result queries.
- Unpublished properties never appear in public search and cannot be favourited (`404`).
- Favourites endpoints require authentication (`401`) and CSRF protection on mutating requests (`403` without token).
- No commits, pushes, or merges performed for Phase 3.

## Unresolved issues

- None for backend Phase 3 scope.

## Can Phase 4 start?

**Yes (backend scope)** — once you approve Phase 3 (and confirm whether to commit/push Phase 3 to `suthakaran-a`).
