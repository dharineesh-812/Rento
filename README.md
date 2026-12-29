# Rento — Universal Rental Marketplace

**Rento** is a peer-to-peer marketplace for renting and lending eligible physical assets across categories — a customer can rent a camera today and list their own drill tomorrow using the **same account**. Properties are just one category, not the product.

> **Specification status (v2.0 — 29 December 2026):** This README reflects the **Rento Universal Rental Marketplace Blueprint v2.0**, which supersedes the earlier home-rental-only specification. The v2.0 architecture and features listed below are **proposed requirements and contracts, not completed features or test results**. Existing code on `main` reflects the paused earlier home-rental-only prototype (Phases 0–2) and is awaiting the v2.0 Phase 0 recovery plan before further implementation.

---

## Core Product & Scope

- **Single peer account (`USER`):** Every registered user can act in both **renter** and **owner** contexts. Owner verification (`UNVERIFIED` / `PENDING` / `VERIFIED` / `REJECTED`) is a profile flag, not a separate auth role.
- **One listing = one physical asset:** Multiple physical copies use separate listings. Pickup and return are in person (no shipping/courier logistics).
- **Synthetic/test development mode:** All local/demo environments run with synthetic accounts, synthetic verification, and mock/test payments (`INR`, default country India). **No live funds, government ID collection, real escrow, regulated wallets, or real payouts.**
- **Explicit exclusions:** Live payment processing, real-money payouts, real identity documents, multi-unit inventory per listing, shipping logistics, IoT hardware, native mobile app, regulated long-term lease contracts, and external search clusters (e.g., Elasticsearch).

### Initial Category Catalogue

New categories use the same assets, dynamic attributes, pricing rules, and bookings tables (no schema changes required per category).

| Category | Example assets | Dynamic fields | Allowed pricing units |
| --- | --- | --- | --- |
| Electronics | Camera, laptop, projector | brand, model, accessories, condition | `HOUR`, `DAY`, `WEEK` |
| Vehicles | Bicycle, scooter, car | brand, model, year, meter unit, fuel | `HOUR`, `DAY`, `KM` hybrid |
| Tools | Drill, pressure washer | power, tool type, accessories | `HOUR`, `DAY` |
| Machinery | Tractor, generator | power, capacity, meter unit | `DAY`, `OPERATING_HOUR` hybrid |
| Properties | Hall, workspace, apartment | type, area, capacity, amenities | `HOUR`, `DAY`, `MONTH` |
| Furniture | Table, chair | material, dimensions | `DAY`, `WEEK`, `MONTH` |
| Event equipment | Speakers, lighting | wattage, accessories | `EVENT`, `DAY` |
| Sports | Cricket kit, camping gear | size, sport, condition | `HOUR`, `DAY` |
| Fashion | Suit, dress | size, fabric | `DAY`, `EVENT` |
| Books | Textbook | author, edition, ISBN | `WEEK`, `MONTH` |

*Demo note:* Initial demo enables electronics, tools, bicycles, event equipment, and furniture. Motor vehicles, machinery, and residential properties use synthetic demonstrations only.

### Actors & Roles

| Actor | Allowed | Prohibited |
| --- | --- | --- |
| **Guest** | Browse/search published assets, categories, and public reviews | Booking, messaging, writes, private pickup addresses |
| **`USER` (renter context)** | Quote, request booking, pay (test mode), extend, return, review, dispute | Booking own asset, viewing other users' private data |
| **`USER` (owner context)** | Draft/edit assets, submit for moderation, manage calendar, approve/reject, handover, inspect return, view earnings | Publishing without verification/moderation, editing others' assets |
| **`ADMIN`** | Moderate categories, verifications, assets, disputes; suspend users; view audit logs and aggregate metrics | Impersonating users, exposing private evidence, mutating financial ledger directly |

---

## Target Architecture & Tech Stack (v2.0)

| Layer | Planned Technology |
| --- | --- |
| **Web client** | React JavaScript (JSX), Vite, React Router, TanStack Query, React Hook Form, Zod, Tailwind CSS, shadcn/ui-compatible JS setup, Lucide, Recharts, Leaflet/OpenStreetMap |
| **Backend services** | Java 21, Spring Boot, Spring MVC, Spring Data JPA, Jakarta Validation, Maven Wrapper |
| **API Gateway** | Spring Cloud Gateway (routing, CORS, throttling, correlation IDs) |
| **Identity & Security** | Spring Security, RS256 JWT (10-min in-memory access token), rotating opaque 256-bit HttpOnly refresh cookie (`7 days`, CSRF double-submit + Origin check), BCrypt |
| **Persistence** | MySQL 8.4 (InnoDB / `utf8mb4`), Flyway per service (isolated schemas, no cross-schema joins or FKs; no PostgreSQL/MongoDB) |
| **Infrastructure** | Redis, RabbitMQ (transactional outbox + idempotent inbox), MinIO (private objects), Mailpit, Docker Compose |
| **Payments** | Local mock provider by default; Razorpay test mode only; double-entry demo ledger (`INR`) |
| **Optional ML (`ai-service`)** | Python, FastAPI, scikit-learn (advisory only; graceful fallback) |
| **Tests & CI** | JUnit, Mockito, MySQL Testcontainers, Vitest, React Testing Library, Playwright, GitHub Actions |

### Service Topology

```text
Browser (React :5173) -> Gateway (:8080, /api/v1/**)
  |-- Auth (:8081) --------- MySQL rento_auth
  |-- Core (:8082) --------- MySQL rento_core
  |-- Payment (:8083) ------ MySQL rento_payment
  |-- Notification (:8084) - MySQL rento_notification
  '-- AI (:8000, optional) - no authoritative data

Auth / Core / Payment -> transactional outbox -> RabbitMQ (rento.events) -> consumers
Core -> MinIO (private objects)  |  Gateway / Auth -> Redis
Notification -> SMTP / Mailpit   |  Payment -> mock or Razorpay test provider
```

### Target Repository Layout

```text
rento/
  frontend/src/{app,components,features,pages,lib,styles}
  gateway-service/src/{main,test}
  auth-service/src/{main,test}
  core-service/src/{main,test}
  payment-service/src/{main,test}
  notification-service/src/{main,test}
  ai-service/{app,tests,training}
  infrastructure/{mysql,rabbitmq,minio}
  docs/{requirements,architecture,api,database,ui,phases}
  scripts/{dev,verification}
  tests/e2e/
  docker-compose.yml
  .env.example
  .github/workflows/ci.yml
```

### Key Domain & API Conventions

- **Data types:** UUID `CHAR(36)` IDs, money `DECIMAL(19,2)` in `INR` (JSON strings, `HALF_UP` rounding), quantities `DECIMAL(14,3)`, rates `DECIMAL(19,4)`, timestamps `DATETIME(6)` UTC.
- **API contracts:** Base path `/api/v1` via Gateway; errors return `{ code, message, status, traceId, fieldErrors }`; paginated lists return `{ items, page, size, totalElements, totalPages }`; reservation and financial mutations require `Idempotency-Key`.
- **Pricing & booking:** Immutable versioned pricing rules (`DURATION`, `EVENT`, `USAGE_HYBRID`), 10-minute single-use quotes, half-open intervals `[startAt, endAt)`, asset-row locking (`SELECT ... FOR UPDATE`) to prevent double bookings, OTP-verified handover, manual meter readings, extensions, return inspection, disputes, and double-entry demo settlement ledger.
- **Media limits:** Public listing images JPEG/PNG/WebP (≤ 5 MiB, max 8/asset, content-validated, metadata stripped); private inspection/dispute evidence max 10 images via short-lived authorized URLs.
- **Release boundaries:**
  - **MVP (Phases 0–8):** Identity, categories, multi-category assets, moderation, search, calendar, quotes, conflict-safe bookings, mock/test payments, handover/OTP, usage, extensions, return, deposit settlement, disputes, reviews, and dashboards.
  - **Complete v2 demo (Phases 9–10, 12):** Messaging, notification worker, email (Mailpit), reporting, refined UI, security hardening, and Docker Compose deployment.
  - **Optional (Phase 11):** Rule-based price suggestion / ML recommendations with graceful fallback.

---

## Development Phases & Team Plan

| Phase | Focus | Gate before next phase |
| --- | --- | --- |
| **0** | Audit & recovery plan | Read v2.0 spec; classify `REUSE / REFACTOR / REPLACE`; no destructive changes |
| **1** | Foundation (Gateway/Auth/Core skeletons, MySQL schemas, Flyway, React shell) | Clean startup, empty MySQL migrations, health checks, frontend build |
| **2** | Identity (RS256 JWT, refresh rotation, reset, verification, roles) | Login/refresh/logout, reset, owner verification switch, `401`/`403` |
| **3** | Catalogue (dynamic attributes, assets, images, MinIO, moderation) | Multi-category assets (camera, tool, bike), EAV validation, ownership |
| **4** | Search (filters, indexes, availability calendar, favorites) | Category + date + unit-safe rate filters, responsive UI |
| **5** | Booking (pricing engine, immutable quotes, holds, locking) | Concurrent MySQL overlap test, adjacent bookings, hold expiry |
| **6** | Payment (mock/test provider, webhooks, outbox/inbox, refunds) | Verified captures only, idempotency, late-payment refund |
| **7** | Rental (handover/OTP, usage readings, extensions, inspection) | Wrong/expired OTP, extension conflicts, nondecreasing readings |
| **8** | Settlement (double-entry ledger, reconciliation, disputes, reviews) | Balance invariants, refund/top-up, no duplicate settlement |
| **9** | Communication (notifications, Mailpit, messaging, analytics) | Broker recovery, participant isolation, ledger-derived metrics |
| **10** | UX & Admin (audit, security, responsive/a11y polish) | All routes wired, browser checks across 5 widths |
| **11** | Optional AI (rule baseline / ML price guidance) | No synthetic accuracy claims; core works with AI offline |
| **12** | Release (CI, Docker Compose, E2E journeys, backups) | Clean local startup and passing required tests |

---

## Collaboration & Branching Workflow

Both contributors work on separate branches and **do not commit directly to `main`**.

- Existing contributor branches: `dharineesh-812` and `suthakaran-a`.
- For new v2.0 phases, use `feature/<phase>-<module>` branches and integrate via Pull Request into `main`.

### Collaborator Quick Start

```bash
git clone https://github.com/dharineesh-812/Rento.git
cd Rento
git checkout -b feature/<phase>-<module>
git push -u origin feature/<phase>-<module>
```

### Target Local Setup Notes (once v2.0 Phase 1 is implemented)

1. Verify prerequisites: Java 21, Node.js (compatible with pinned Vite), Git, Docker, and Docker Compose.
2. Copy `.env.example` to `.env` and populate local-only values — **never commit `.env` or `local-keys/`**.
3. Generate local RSA keys for `auth-service` (`local-keys/private.pem`, `local-keys/public.pem`).
4. Start infrastructure with `docker compose --profile infra up -d` (MySQL 8.4, Redis, RabbitMQ, MinIO, Mailpit).
5. Run each required JVM service with its Maven Wrapper (`.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev`) and start the web client from `frontend/` (`npm ci && npm run dev`, proxying `/api` to `http://localhost:8080`).

---

## Working Rules

- Follow the phase gates in the v2.0 blueprint — never skip phases or claim unrun checks passed.
- Never edit an applied Flyway migration; add numbered forward migrations per owning service.
- Keep secrets, keys, and live payment credentials out of Git; commit only `.env.example`.
- All changes stay on feature/contributor branches until approved and merged into `main`.
