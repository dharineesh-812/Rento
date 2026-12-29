# Phase 1 Report — Foundation (Rento v2.0, Backend & Infra Scope)

* **Status:** **PASS** *(backend & infra foundation; `/frontend` React JSX handled by Member B `dharineesh-812`)*
* **Date:** 2026-12-29
* **Branch:** `suthakaran-a` (not committed or pushed)

## Scope Delivered

- Removed the old v1.0 residential monolith (`backend/`) per explicit owner approval (`27f4ff5` remains as Git checkpoint).
- Added `infrastructure/mysql/init.sql` creating 4 isolated MySQL 8.4 schemas & least-privilege users (`rento_auth`, `rento_core`, `rento_payment`, `rento_notification`).
- Added `docker-compose.yml` (`--profile infra`) with:
  - MySQL `8.4` bound to **`127.0.0.1:3307:3306`** (avoiding local conflict on `3306`)
  - Redis `7-alpine` (`6379`)
  - RabbitMQ `3-management-alpine` (`5672`, `15672`)
  - MinIO (`9000`, `9001`)
  - Mailpit (`1025`, `8025`)
- Updated `.env.example` with all v2.0 placeholder environment variables (no real secrets).
- Scaffolded the 3 Phase 1 JVM microservices (Spring Boot `3.4.3`, Java bytecode target `21`, running on JDK `25.0.5.1` + Maven `3.9.9`):
  - **`gateway-service` (:8080):** Spring Cloud Gateway `2024.0.0`, route wiring to Auth & Core, CORS allowlist, `CorrelationIdFilter` (`X-Correlation-Id`), `GET /api/v1/health`, `GET /actuator/health` (`show-details: never`).
  - **`auth-service` (:8081):** MySQL `rento_auth` datasource, `ddl-auto: validate`, Flyway `V1__baseline.sql`, v2 `ApiError` shape, minimal stateless `SecurityConfig`, `GET /actuator/health`, OpenAPI docs.
  - **`core-service` (:8082):** MySQL `rento_core` datasource, `ddl-auto: validate`, Flyway `V1__baseline.sql`, v2 `ApiError` shape, minimal stateless `SecurityConfig`, `GET /actuator/health`, OpenAPI docs.
- Included `docker-java.properties` (`api.version=1.44`) in `auth-service` and `core-service` tests for Docker Engine `29.8.0` compatibility.

## Commands Run and Results

| Service / Command | Result |
| --- | --- |
| `gateway-service`: `mvn test -B` | **BUILD SUCCESS** — `GatewayHealthTest` (2/2 passed: `/api/v1/health`, `/actuator/health`) |
| `gateway-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/gateway-service-0.0.1-SNAPSHOT.jar` |
| `auth-service`: `mvn test -B` | **BUILD SUCCESS** — `AuthBaselineIntegrationTest` (1/1 passed: empty `rento_auth` MySQL 8.4 Flyway v1 + `/actuator/health`) |
| `auth-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/auth-service-0.0.1-SNAPSHOT.jar` |
| `core-service`: `mvn test -B` | **BUILD SUCCESS** — `CoreBaselineIntegrationTest` (1/1 passed: empty `rento_core` MySQL 8.4 Flyway v1 + `/actuator/health`) |
| `core-service`: `mvn package -DskipTests -B` | **BUILD SUCCESS** — `target/core-service-0.0.1-SNAPSHOT.jar` |

## Security Checks

- All local infrastructure ports bound strictly to `127.0.0.1`.
- `.env.example` contains placeholders/dev defaults only; no real secrets committed.
- Actuator health details hidden (`show-details: never`).
- Independent MySQL schema credentials prepared per service; zero cross-schema grants.
- No commits, pushes, or merges performed.

## Known Issues / Follow-ups

- Maven Wrapper (`mvnw.cmd`) can be generated inside each service once ready (global Maven `3.9.9` at `C:\Users\asuth\tools\apache-maven-3.9.9` was used here).
- Frontend React JSX app shell is handled separately by Member B (`dharineesh-812`).
- Old v1 docs (`docs/blueprint.md`, `docs/traceability.md`, `docs/reports/`) are still present for historical reference — confirm if you want them archived/removed.

## Next Phase Readiness

**Ready for Phase 2 — Identity (R01)** in `auth-service` (`rento_auth` UUID schema, RS256 JWT + opaque rotating refresh cookie, double-submit CSRF, password reset, synthetic owner verification, admin user/verification moderation).
