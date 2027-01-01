# Phase 3 Report — Catalogue / R02 (Rento v2.0, `core-service`)

* **Status:** **PASS** *(backend scope; `/frontend` React JSX handled by Member B `dharineesh-812`)*
* **Date:** 2027-01-01
* **Branch:** `suthakaran-a` (not committed or pushed)
* **Requirements / Tests:** R02 / T03, T04

## Scope Delivered

- Added Flyway migration `core-service/src/main/resources/db/migration/V2__create_catalogue_schema.sql` (`V1__baseline.sql` untouched):
  - `categories`, `category_attributes`, `assets` (with `FULLTEXT(title, description)` and **no** residential-only universal columns), `asset_attribute_values` (typed EAV columns), `asset_locations`, `asset_images` (JPEG/PNG/WebP), `audit_logs`, `outbox_events`.
  - Seeded 6 initial categories (`ELECTRONICS`, `TOOLS`, `VEHICLES`, `EVENT_EQUIPMENT`, `FURNITURE`, `PROPERTIES`) and sample attributes.
- Added RS256 **public-key-only** JWT verification (`Rs256JwtVerifier`, `BearerJwtFilter`, `SecurityConfig`), v2 `GlobalExceptionHandler`, `PageResponse`.
- Implemented `AssetImageStorage` (magic-byte JPEG/PNG/WebP check, max 5 MiB, max 8 per asset, UUID object keys, path-traversal check).
- Implemented `CategoryController`, `AssetController` (static `/mine` matched before `/{id}`), and `AdminCatalogueController`:
  - Dynamic runtime categories & attributes without schema changes.
  - Typed EAV validation on update + required attribute enforcement on submit.
  - Material edits on `PUBLISHED` return asset to `PENDING_REVIEW`; `PAUSE`/`RESUME`/`ARCHIVE` lifecycle.
  - Private `pickupAddress` hidden from non-owners/non-admins; unpublished assets return `404`.
  - Admin `APPROVE`/`REJECT`/`SUSPEND`/`RELEASE` with optimistic `version` check and `audit_logs`.
- Added `CatalogueIntegrationTest` (T03 & T04) and updated `CoreBaselineIntegrationTest` to expect schema version `2`.

## Commands Run and Results

| Command | Result |
| --- | --- |
| `core-service`: `mvn test -B` | **BUILD SUCCESS** — `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (`CoreBaselineIntegrationTest` 1/1, `CatalogueIntegrationTest` **T03 & T04** 2/2 on MySQL 8.4.13) |
| `core-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/core-service-0.0.1-SNAPSHOT.jar` |

## Security Checks

- `core-service` verifies RS256 tokens using the public key only (no private key).
- Owner cannot touch another owner's asset (`403`); unpublished assets and images return `404`.
- Private `pickupAddress` is stripped from public asset responses.
- Image uploads checked by magic bytes (JPEG/PNG/WebP), capped at 5 MiB and 8 per asset.
- Optimistic `version` checks enforced on edits and moderation decisions.
- No commits, pushes, or merges performed for Phase 3.

## Next Phase Readiness

**Ready for Phase 4 — Search (R03)** in `core-service` (public search filters, FULLTEXT keyword search, availability blocks/calendar, `saved_assets` favourites).
