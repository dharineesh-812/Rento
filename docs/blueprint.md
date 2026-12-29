# Rento

Project blueprint and build instructions for Antigravity. This file is the single source of truth.

## 1. Agent rules (apply to every phase)

- Start at Phase 0. Build one phase at a time, then stop and wait for the owner's approval.
- Before a phase: read this blueprint and all earlier completion reports, inspect the repository and Git status, confirm prerequisites, and preserve working features.
- Deliver backend, MySQL migrations, API contracts, frontend integration, validation, authorization and tests for the phase.
- No features outside the phase. Do not commit or push.
- After a phase: run backend tests, frontend tests, lint and production build; verify migrations on an empty database, affected APIs, browser workflows and security.
- Update `docs/traceability.md` and write `docs/reports/phase-N.md` with actual commands, results and unresolved issues. Never claim completion if anything failed or was not run.

## 2. Product

Rento is a web platform where owners list rental homes and tenants search, request and manage rentals.

| Role | Can do |
| --- | --- |
| Tenant | Search listings, save favourites, request a rental, view own leases and payments |
| Owner | Manage own listings and photos, approve or reject requests, view own leases and payments |
| Admin | Approve listings, suspend users, view the audit log |

Out of scope for version 1: real payment gateway, chat, maps, mobile app, AI features.

## 3. Stack and conventions

- Backend: Java 21, Spring Boot (current stable), Spring Security, Spring Data JPA, Maven.
- Database: MySQL 8 with Flyway migrations. Never edit an applied migration.
- Frontend: React, TypeScript, Vite, React Router. Tests: JUnit with Testcontainers, Vitest, Playwright.
- Layout: `/backend`, `/frontend`, `/docs`. Secrets come from environment variables; commit only `.env.example`.
- API under `/api/v1`, documented with OpenAPI. Errors use one shape: `code`, `message`, `fieldErrors`. Lists are paginated.
- Auth: BCrypt passwords, JWT in an HttpOnly cookie, CSRF protection. Check both role and record ownership on the server.
- Money uses `DECIMAL(10,2)` in INR. Timestamps are stored in UTC.

## 4. Data model

| Table | Key fields |
| --- | --- |
| `users` | `id`, `name`, `email` (unique), `password_hash`, `role`, `status` |
| `properties` | `id`, `owner_id`, `title`, `description`, `city`, `address`, `type`, `bedrooms`, `monthly_rent`, `deposit`, `status` |
| `property_images` | `id`, `property_id`, `path`, `position` |
| `favourites` | `user_id`, `property_id` (unique pair) |
| `rental_requests` | `id`, `property_id`, `tenant_id`, `start_date`, `months`, `status` |
| `leases` | `id`, `request_id` (unique), `start_date`, `end_date`, `monthly_rent`, `status` |
| `payments` | `id`, `lease_id`, `due_date`, `amount`, `status`, `paid_at`, `idempotency_key` (unique) |
| `audit_logs` | `id`, `actor_id`, `action`, `entity`, `entity_id`, `created_at` |

## 5. Business rules

- Registration allows only Tenant or Owner. The first admin is seeded from environment variables.
- Listing states: `DRAFT`, `PENDING`, `PUBLISHED`, `REJECTED`, `ARCHIVED`. Only `PUBLISHED` listings are public. Editing a published listing returns it to `PENDING`.
- Request states: `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`. Only the listing owner approves or rejects; only the requesting tenant cancels, while `PENDING`.
- Leases for one property never overlap. Approval locks the property row and checks dates in one transaction; an overlap returns HTTP 409.
- Approval creates the lease and its monthly payment schedule. Payment is simulated and idempotent.
- Uploads: JPEG or PNG only, at most 5 MB each and 8 per listing, checked by content, stored under generated names.

## 6. Phases

### Phase 0: Foundation

- **Build:** Repository layout, Spring Boot and React skeletons, MySQL connection, Flyway baseline, error format, health endpoint, README, traceability and report files.
- **API:** `GET /api/v1/health`
- **Accept when:** App starts from the README; empty-database migration, tests, lint and build pass.

### Phase 1: Accounts (R1)

- **Build:** `users` table, register, login, logout, current user, role-protected routes, admin seed, login rate limit.
- **API:** `POST /auth/register`, `/auth/login`, `/auth/logout`; `GET /auth/me`
- **Accept when:** Duplicate email and weak password rejected; 401 and 403 cases tested.

### Phase 2: Listings (R2)

- **Build:** Owner create, edit, archive, images, submit for review; admin approve or reject.
- **API:** `POST, GET, PUT /properties`; `POST /properties/{id}/images`, `/submit`; `POST /admin/properties/{id}/decision`
- **Accept when:** An owner cannot touch another owner's listing; unpublished listings stay private.

### Phase 3: Search (R3)

- **Build:** Public search by city, type, bedrooms and rent; sorting, pagination, detail page, favourites.
- **API:** `GET /properties`, `/properties/{id}`; `PUT, DELETE /favourites/{id}`; `GET /favourites`
- **Accept when:** Combined filters and empty results work; queries are indexed.

### Phase 4: Requests and leases (R4)

- **Build:** Request, cancel, approve, reject; lease creation; dashboards.
- **API:** `POST /requests`; `POST /requests/{id}/decision`, `/cancel`; `GET /requests`, `/leases`
- **Accept when:** Two simultaneous approvals for overlapping dates give exactly one lease.

### Phase 5: Payments (R5)

- **Build:** Payment schedule, simulated payment, history, overdue status. Include schedule creation for leases made in Phase 4.
- **API:** `GET /leases/{id}/payments`; `POST /payments/{id}/pay`
- **Accept when:** Repeating a payment with the same key charges once; other users get 403.

### Phase 6: Administration (R6)

- **Build:** User suspension, audit log, basic counts.
- **API:** `GET /admin/users`, `/admin/audit`; `POST /admin/users/{id}/status`
- **Accept when:** Suspended users lose access at once; admin actions are logged.

### Phase 7: Hardening and release

- **Build:** Security review, accessibility and mobile checks, end-to-end tests, Docker Compose, deployment notes.
- **API:** No new features
- **Accept when:** A clean machine can run the full app and all tests pass.

Payment schedules are built in Phase 5; Phase 4 creates the lease only.

## 7. Traceability and report format

| Requirement | Phase | Code | Tests | Status |
| --- | --- | --- | --- | --- |
| R1 to R6 (one row per acceptance check) | 1 to 6 | File paths | Test names | Not started / Passed / Failed |

Each report lists: scope delivered, files and migrations changed, API changes, commands run with results, security checks, unresolved issues and whether the next phase can start.
