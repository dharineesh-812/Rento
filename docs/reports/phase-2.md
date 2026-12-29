# Phase 2 Report: Listings / R2 (Backend Scope)

**Branch:** `suthakaran-a`  
**Scope:** Backend only (`/frontend` is handled separately by `dharineesh-812`).

## Scope delivered

- Added `properties` and `property_images` tables via Flyway migration `V3__create_properties.sql` (`DECIMAL(10,2)` for `monthly_rent` and `deposit`, FK constraints, status/type/amount check constraints, indexes on `(owner_id, status)` and `(status)`). `V1__baseline.sql` and `V2__create_users.sql` were untouched.
- Added domain entities & repositories: `Property`, `PropertyImage`, `PropertyType`, `PropertyStatus`, `PropertyDecision`, `PropertyRepository`, `PropertyImageRepository`.
- Added shared `PageResponse<T>` for paginated list endpoints.
- Added `PropertyImageStorage`: validates **JPEG and PNG strictly by magic bytes/content**, enforces max 5 MB per file and max 8 images per listing, stores files under generated UUID names with path traversal protection.
- Added `PropertyService`, `PropertyController`, and `AdminPropertyController`:
  - Owner create (`DRAFT`), list own listings (paginated), view, edit (editing `PUBLISHED` returns it to `PENDING`; `ARCHIVED` cannot be edited), archive (`ARCHIVED`), submit for review (`DRAFT`/`REJECTED` → `PENDING`), upload/read images.
  - Admin approve (`PUBLISHED`) or reject (`REJECTED`) on `PENDING` listings.
  - Strict server-side ownership & visibility enforcement: another owner gets `403`, unpublished listings stay `404` / hidden from public and tenants.
- Added `MaxUploadSizeExceededException` handling in `GlobalExceptionHandler`.
- Updated `SecurityConfig` to allow public `GET /api/v1/properties`, `GET /api/v1/properties/*`, and `GET /api/v1/properties/*/images/*` while service-layer checks enforce `PUBLISHED`-only public visibility.
- Added `PropertyIntegrationTest` against empty MySQL 8.4 Testcontainers and updated `FlywayBaselineIntegrationTest` to expect schema version `3`.

## Files and migrations changed

- Added:
  - `backend/src/main/resources/db/migration/V3__create_properties.sql`
  - `backend/src/main/java/com/rento/api/PageResponse.java`
  - `backend/src/main/java/com/rento/property/PropertyType.java`
  - `backend/src/main/java/com/rento/property/PropertyStatus.java`
  - `backend/src/main/java/com/rento/property/PropertyDecision.java`
  - `backend/src/main/java/com/rento/property/Property.java`
  - `backend/src/main/java/com/rento/property/PropertyImage.java`
  - `backend/src/main/java/com/rento/property/PropertyRepository.java`
  - `backend/src/main/java/com/rento/property/PropertyImageRepository.java`
  - `backend/src/main/java/com/rento/property/PropertyImageStorage.java`
  - `backend/src/main/java/com/rento/property/PropertyRequest.java`
  - `backend/src/main/java/com/rento/property/PropertyDecisionRequest.java`
  - `backend/src/main/java/com/rento/property/PropertyImageResponse.java`
  - `backend/src/main/java/com/rento/property/PropertyResponse.java`
  - `backend/src/main/java/com/rento/property/PropertyService.java`
  - `backend/src/main/java/com/rento/property/PropertyController.java`
  - `backend/src/main/java/com/rento/property/AdminPropertyController.java`
  - `backend/src/test/java/com/rento/property/PropertyIntegrationTest.java`
  - `docs/reports/phase-2.md`
- Modified:
  - `backend/src/main/resources/application.yml` (multipart & upload config)
  - `backend/src/main/java/com/rento/config/SecurityConfig.java` (public GET property/image routes)
  - `backend/src/main/java/com/rento/api/error/GlobalExceptionHandler.java` (max upload size handler)
  - `backend/src/test/java/com/rento/FlywayBaselineIntegrationTest.java` (expects schema version `3`)
  - `.env.example` (added `UPLOAD_DIR=./uploads`)
  - `docs/traceability.md`
- Migrations added: `V3__create_properties.sql` (`V1` and `V2` untouched).

## API changes

- `POST /api/v1/properties` — Owner only. Creates listing in `DRAFT` (`201`).
- `GET /api/v1/properties` — Paginated. `ADMIN` sees all; `OWNER` sees own; `TENANT`/public sees `PUBLISHED` only.
- `GET /api/v1/properties/{id}` — Returns listing if `PUBLISHED`, owning `OWNER`, or `ADMIN`; otherwise `404`.
- `PUT /api/v1/properties/{id}` — Owning `OWNER` only (`403` otherwise). Editing `PUBLISHED` returns it to `PENDING`.
- `POST /api/v1/properties/{id}/archive` — Owning `OWNER` only. Sets status to `ARCHIVED`.
- `POST /api/v1/properties/{id}/submit` — Owning `OWNER` only. Moves `DRAFT`/`REJECTED` to `PENDING`.
- `POST /api/v1/properties/{id}/images` — Owning `OWNER` only. Multipart upload (`file`): JPEG/PNG checked by content, <= 5 MB, <= 8 per listing, UUID filename (`201`).
- `GET /api/v1/properties/{id}/images/{imageId}` — Serves image if listing is visible to caller; otherwise `404`.
- `POST /api/v1/admin/properties/{id}/decision` — `ADMIN` only (`403` otherwise). `APPROVE` → `PUBLISHED`, `REJECT` → `REJECTED` (requires `PENDING`).

## Commands run and results

| Command | Result |
| --- | --- |
| `mvn test -B` (Java 25, Maven 3.9.9, Docker 29.8.0) | **Passed** — `Tests run: 13, Failures: 0, Errors: 0, Skipped: 0` |
| ↳ `GlobalExceptionHandlerTest` | 3 passed, 0 failed |
| ↳ `HealthControllerTest` | 2 passed, 0 failed |
| ↳ `AuthIntegrationTest` (MySQL 8.4 Testcontainers) | 5 passed, 0 failed |
| ↳ `FlywayBaselineIntegrationTest` (MySQL 8.4 Testcontainers) | 1 passed, 0 failed (migrated empty DB to v3) |
| ↳ `PropertyIntegrationTest` (MySQL 8.4 Testcontainers) | 2 passed, 0 failed |
| `mvn package -DskipTests -B` | **Passed** — `BUILD SUCCESS` (`target/rento-backend-0.0.1-SNAPSHOT.jar`) |

## Security checks

- Owner cannot edit, submit, archive, or upload images to another owner's listing (`403`).
- Unpublished listings and their images return `404` to public/tenants/other owners.
- Non-admin users receive `403` on `/api/v1/admin/properties/{id}/decision`.
- Image uploads checked by magic bytes (fake `.jpg` text files rejected), capped at 5 MB and 8 images/listing, stored under generated UUID names with path normalization.
- All mutating endpoints remain CSRF-protected.
- No commits, pushes, or merges performed for Phase 2.

## Unresolved issues

- Search filters (city, type, bedrooms, rent), sorting, and favourites are intentionally deferred to Phase 3.
- Local disk storage is used for images; cloud/object storage can be swapped in during deployment hardening if desired.

## Can Phase 3 start?

**Yes (backend scope)** — once you approve Phase 2 (and confirm whether to commit/push Phase 2 to `suthakaran-a`).
