# Architecture Decisions — Rento Universal Rental Marketplace v2.0

**Date:** 2026-12-29  
**Status:** Proposed for Phase 0 approval (no implementation code written yet).

## Baseline Decisions (from Blueprint v2.0)

| ID | Decision | Rationale |
| --- | --- | --- |
| ADR-01 | Separate deployable services: `gateway-service` (:8080), `auth-service` (:8081), `core-service` (:8082), `payment-service` (:8083), `notification-service` (:8084), optional `ai-service` (:8000) | Clear ownership boundaries; Phase 1 starts with Gateway + Auth + Core only; Payment & Notification added in their phases |
| ADR-02 | Single MySQL 8.4 server locally with isolated schemas (`rento_auth`, `rento_core`, `rento_payment`, `rento_notification`), independent credentials, and separate Flyway histories | No cross-schema joins, direct reads, or cross-service FKs; external IDs stored as `CHAR(36)` values only |
| ADR-03 | Sync REST for immediate reads/mutations (2s connect / 5s read timeouts); RabbitMQ topic exchange `rento.events` for durable async events with transactional outbox + idempotent inbox | Never hold DB row locks during HTTP or payment-provider calls |
| ADR-04 | Money `DECIMAL(19,2)` INR (`BigDecimal`), quantities `DECIMAL(14,3)`, rates `DECIMAL(19,4)`, timestamps `DATETIME(6)` UTC, application-generated UUID `CHAR(36)` IDs | Exact financial math, consistent ordering, zero floating-point rounding drift |
| ADR-05 | MySQL is the single source of reservation truth (`SELECT id FROM assets WHERE id=? FOR UPDATE` + `READ_COMMITTED` isolation) | Proven necessary by our earlier concurrency test against MySQL 8.4 InnoDB `REPEATABLE READ` |
| ADR-06 | Manual meter readings by default; no fake GPS; no fabricated ML predictions | Demo honesty and simplicity |
| ADR-07 | Mock payment provider default; Razorpay test mode optional; never trust frontend payment callbacks | Zero live funds or real PCI scope |
| ADR-08 | Single monorepo, phase gates, append-only migrations per service, dev seeds gated by profile | Clean collaboration with `dharineesh-812` |

## Pending Version Pins (to confirm before Phase 1)

| Component | Candidate Pin | Notes |
| --- | --- | --- |
| Java bytecode target | `21` (`--release 21`) | Running locally on JDK `25.0.5.1` until JDK 21 is installed if desired |
| Spring Boot | `3.4.3` | Already cached in local `.m2` repository and tested on JDK 25 + MySQL 8.4 |
| Spring Cloud BOM | `2024.0.0` (verify against official matrix) | For `gateway-service` (`spring-cloud-starter-gateway`) |
| MySQL Docker image | `mysql:8.4` | Already pulled locally |
| Testcontainers | `1.20.5` + `docker-java.properties` (`api.version=1.44`) | Verified working with Docker Engine `29.8.0` |
| Maven Wrapper | `3.9.9` | Bundled in every JVM service so no global Maven install is required |
| Infrastructure images | Redis `7-alpine`, RabbitMQ `3-management-alpine`, MinIO, Mailpit | Started under Docker Compose profile `infra` |

## Recovery & Migration Strategy (Old `backend/` → v2.0 Microservices)

* **Recommended (cleanest):** Create the new top-level service folders (`gateway-service/`, `auth-service/`, `core-service/`, `infrastructure/`, `docker-compose.yml`) alongside the existing repo, each with its own fresh `V1__baseline.sql` targeting `rento_auth`, `rento_core`, etc. — **no edits to existing applied migrations** and no impact on existing `V1..V4` files until you approve archiving/removing the old `backend/` monolith.
* **Database host port:** Use Docker host port **`3307`** mapped to container `3306` to avoid conflicting with the existing local process on `3306`.
* **Fallback/checkpoint:** Commit `27f4ff5` (`suthakaran-a`) and `1132e3b` (`main`) remain intact as Git checkpoints.
