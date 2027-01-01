# Requirements Traceability — Rento Universal Rental Marketplace v2.0

| Req ID | Description | Owning Service(s) | Acceptance Tests | Phase | Status |
| --- | --- | --- | --- | --- | --- |
| R01 | Identity, RS256 auth, rotating refresh cookie, CSRF, profile, synthetic owner verification | `auth-service` | T01, T02 | 2 | **Passed** (`IdentityIntegrationTest` 2/2, `AuthBaselineIntegrationTest` 1/1) |
| R02 | Dynamic catalogue, typed attributes (EAV), multi-category assets, image validation, moderation | `core-service` | T03, T04, T24 | 3 | **Passed** (`CatalogueIntegrationTest` 2/2, `CoreBaselineIntegrationTest` 1/1) |
| R03 | Search, filters (unit-safe rates), availability calendar, `saved_assets` favourites | `core-service` | T05 | 4 | **Passed** (`SearchIntegrationTest` 1/1, `CoreBaselineIntegrationTest` 1/1) |
| R04 | Immutable versioned pricing rules, quote engine, concurrency-safe holds & booking approval | `core-service` | T06, T07, T08 | 5 | **Passed** (`PriceCalculatorUnitTest` 4/4, `BookingIntegrationTest` 2/2) |
| R05 | Payment adapter (mock/Razorpay test), webhook verification, idempotency, refunds, reconciliation | `payment-service` | T09, T10 | 6 | **Passed** (`PaymentIntegrationTest` 1/1 — T09 & T10) |
| R06 | Handover OTP, immutable usage readings, extensions, return inspection | `core-service` | T11, T12, T13 | 7 | **Passed** (`RentalExecutionIntegrationTest` 1/1 — T11, T12, T13) |
| R07 | Double-entry demo ledger, settlements, disputes, cancellation policy, reviews | `core-service`, `payment-service` | T14, T15, T16, T17 | 8 | Not started |
| R08 | In-booking messaging, RabbitMQ notification worker, Mailpit email, real analytics | `core-service`, `notification-service` | T18, T19 | 9 | Not started |
| R09 | Accessible responsive React JSX frontend, admin tooling (5 widths) | `frontend` (Member B) | T20 | 10 | Not started |
| R10 | Optional FastAPI price baseline / recommendations with graceful fallback | `ai-service` (optional) | T21 | 11 | Not started |
| R11 | Security hardening, CI, Docker Compose, backups/restore, 10k search latency, E2E | All services | T02, T04, T22, T23, T24 | 12 | Not started |

> Note: Old v1.0 home-rental traceability lives in [traceability.md](traceability.md) for historical reference until approved for cleanup.
