# Rento Traceability Matrix

Tracks requirements and acceptance checks against code and tests per [docs/blueprint.md](blueprint.md).

| Requirement | Phase | Code | Tests | Status |
| --- | --- | --- | --- | --- |
| Phase 0: Backend skeleton, MySQL 8 config, Flyway baseline, unified error shape, `GET /api/v1/health` | 0 | `backend/pom.xml`, `backend/src/main/java/com/rento/RentoApplication.java`, `backend/src/main/resources/application.yml`, `backend/src/main/resources/db/migration/V1__baseline.sql`, `backend/src/main/java/com/rento/config/SecurityConfig.java`, `backend/src/main/java/com/rento/config/OpenApiConfig.java`, `backend/src/main/java/com/rento/api/error/ApiError.java`, `backend/src/main/java/com/rento/api/error/GlobalExceptionHandler.java`, `backend/src/main/java/com/rento/api/health/HealthController.java`, `backend/src/test/resources/docker-java.properties` | `HealthControllerTest`, `GlobalExceptionHandlerTest`, `FlywayBaselineIntegrationTest` | Passed |
| R1: Duplicate email rejected | 1 | `backend/src/main/resources/db/migration/V2__create_users.sql`, `backend/src/main/java/com/rento/auth/AuthService.java`, `backend/src/main/java/com/rento/user/UserRepository.java` | `AuthIntegrationTest#duplicateEmailAndWeakPasswordAndAdminRoleRegistrationAreRejected` | Passed |
| R1: Weak password rejected | 1 | `backend/src/main/java/com/rento/auth/RegisterRequest.java`, `backend/src/main/java/com/rento/api/error/GlobalExceptionHandler.java` | `AuthIntegrationTest#duplicateEmailAndWeakPasswordAndAdminRoleRegistrationAreRejected` | Passed |
| R1: 401 and 403 cases tested | 1 | `backend/src/main/java/com/rento/config/SecurityConfig.java`, `backend/src/main/java/com/rento/auth/JwtAuthenticationFilter.java`, `backend/src/main/java/com/rento/auth/AuthController.java` | `AuthIntegrationTest#unauthenticatedAndForbiddenAndMissingCsrfAreEnforced`, `HealthControllerTest#unknownApiEndpointRequiresAuthentication` | Passed |
| R2: Owner cannot touch another owner's listing | 2 | `backend/src/main/java/com/rento/property/PropertyService.java`, `backend/src/main/java/com/rento/property/PropertyController.java` | `PropertyIntegrationTest#ownerLifecycleAndUnpublishedPrivacyAndAdminDecisionAndReReviewOnEdit`, `PropertyIntegrationTest#imageUploadValidatesContentTypeSizeAndCountAndOwnership` | Passed |
| R2: Unpublished listings stay private | 2 | `backend/src/main/java/com/rento/property/PropertyService.java`, `backend/src/main/java/com/rento/config/SecurityConfig.java` | `PropertyIntegrationTest#ownerLifecycleAndUnpublishedPrivacyAndAdminDecisionAndReReviewOnEdit`, `PropertyIntegrationTest#imageUploadValidatesContentTypeSizeAndCountAndOwnership` | Passed |
| R3: Combined filters and empty results work; queries are indexed | 3 | — | — | Not started |
| R4: Two simultaneous approvals for overlapping dates give exactly one lease | 4 | — | — | Not started |
| R5: Repeating a payment with the same key charges once; other users get 403 | 5 | — | — | Not started |
| R6: Suspended users lose access at once; admin actions are logged | 6 | — | — | Not started |
