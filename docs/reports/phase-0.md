# Phase 0 Report: Foundation (Backend Scope)

**Branch:** `suthakaran-a` (branched from `main` at `d885d40`)  
**Scope:** Backend only (per contributor assignment; `/frontend` is handled separately by `dharineesh-812`).

## Scope delivered

- Created `/backend` Spring Boot 3.4.3 Maven project targeting Java 21 (`maven.compiler.release=21`).
- Configured MySQL 8 datasource and Flyway migration settings via environment variables in `application.yml` with UTC timezone enforcement (`RentoApplication.java`, Hibernate `jdbc.time_zone=UTC`, Jackson `time-zone: UTC`).
- Added Flyway baseline migration `V1__baseline.sql` (no domain tables yet; `users` starts in Phase 1).
- Added Spring Security baseline (`SecurityConfig.java`): stateless sessions, cookie-based CSRF token repository, env-configured CORS, permits only `/api/v1/health` and OpenAPI/Swagger endpoints; all other routes require authentication.
- Added OpenAPI configuration (`OpenApiConfig.java`) under `/api/v1/api-docs` and `/api/v1/swagger-ui.html`.
- Added unified error contract `ApiError(code, message, fieldErrors)` and `GlobalExceptionHandler` (`@RestControllerAdvice`).
- Added `GET /api/v1/health` endpoint (`HealthController.java`).
- Added unit/slice tests (`HealthControllerTest`, `GlobalExceptionHandlerTest`) and Testcontainers MySQL 8 integration test (`FlywayBaselineIntegrationTest`).
- Added `.env.example` (no real secrets) and `docs/traceability.md`.

## Files and migrations changed

- Added:
  - `.env.example`
  - `backend/pom.xml`
  - `backend/src/main/java/com/rento/RentoApplication.java`
  - `backend/src/main/java/com/rento/config/SecurityConfig.java`
  - `backend/src/main/java/com/rento/config/OpenApiConfig.java`
  - `backend/src/main/java/com/rento/api/error/ApiError.java`
  - `backend/src/main/java/com/rento/api/error/GlobalExceptionHandler.java`
  - `backend/src/main/java/com/rento/api/health/HealthController.java`
  - `backend/src/main/resources/application.yml`
  - `backend/src/main/resources/db/migration/V1__baseline.sql`
  - `backend/src/test/java/com/rento/api/health/HealthControllerTest.java`
  - `backend/src/test/java/com/rento/api/error/GlobalExceptionHandlerTest.java`
  - `backend/src/test/java/com/rento/FlywayBaselineIntegrationTest.java`
  - `backend/src/test/resources/docker-java.properties`
  - `docs/traceability.md`
  - `docs/reports/phase-0.md`
- Migrations added: `V1__baseline.sql` (not yet applied against a running MySQL 8 instance).
- Existing files modified: none.

## API changes

- `GET /api/v1/health` — Public health check returning `{ "status": "UP", "timestamp": "<UTC ISO-8601>" }`.
- OpenAPI docs configured at `/api/v1/api-docs` and `/api/v1/swagger-ui.html`.

## Commands run and results

| Command | Result |
| --- | --- |
| `git clone https://github.com/dharineesh-812/Rento.git .` | Passed (exit 0) |
| `git checkout -b suthakaran-a` | Passed (exit 0; active branch is `suthakaran-a`) |
| `Get-Command java, javac, mvn, node, npm, docker, mysql` | `java`/`javac` found (JDK `25.0.5.1`, `JAVA_HOME` unset); `mvn` NOT FOUND; `mysql` NOT FOUND; `docker` CLI `29.8.0` found; `node` `v24.18.0` / `npm` `11.16.0` found |
| `docker info --format '{{.ServerVersion}}'` | Failed — Docker daemon not running (`open //./pipe/docker_engine: The system cannot find the file specified`) |
| `mvn test -B` (Java 25, Maven 3.9.9, Docker 29.8.0) | **Passed** — `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0` (`GlobalExceptionHandlerTest`: 3 passed, `HealthControllerTest`: 2 passed, `FlywayBaselineIntegrationTest`: 1 passed against empty MySQL 8.4.13 container) |
| `mvn package -DskipTests -B` (Java 25, Maven 3.9.9) | **Passed** — `BUILD SUCCESS` (`target/rento-backend-0.0.1-SNAPSHOT.jar` built) |
| Empty-database Flyway migration verification | **Passed** — `Successfully applied 1 migration to schema rento, now at version v1 (execution time 00:00.012s)` |
| Frontend tests / lint / build | Out of scope for this backend-only assignment |

## Security checks

- Secrets are read from environment variables only; `.env.example` contains placeholder values only.
- `spring.jpa.open-in-view` disabled; `ddl-auto: validate` enforced so Flyway is the single schema authority.
- CSRF protection enabled with `CookieCsrfTokenRepository.withHttpOnlyFalse()`; HTTP Basic and form login disabled.
- All endpoints except `/api/v1/health` and OpenAPI docs require authentication by default.
- `GlobalExceptionHandler` does not leak stack traces or internal exception messages on HTTP 500.
- No commits, pushes, or merges performed.

## Unresolved issues

1. **Java 25** (`25.0.5.1`) is being used with `<maven.compiler.release>21</maven.compiler.release>` per contributor preference (blueprint lists Java 21; bytecode targets Java 21 so it stays compatible).
2. Confirm whether the branch name should remain `suthakaran-a` or be renamed to your exact GitHub username.
3. Note: Testcontainers logs a minor Flyway warning that MySQL 8.4 is newer than Flyway's tested MySQL 8.1 baseline, though migration v1 succeeded cleanly.

## Can Phase 1 start?

**Yes (backend scope)** — once you approve Phase 0 (and confirm whether to commit/push `suthakaran-a` first).
