# Rento Traceability Matrix

Tracks requirements and acceptance checks per `docs/blueprint.md` Section 7.

> **Branch note:** Branch `dharineesh-812` tracks the **frontend implementation** aligned to backend `origin/main` (`1132e3b`). Backend rows in `origin/main:docs/traceability.md` are verified on the collaborator's branch.

| Requirement | Phase | Code | Tests | Status |
| --- | --- | --- | --- | --- |
| P0-FE-1: React, TypeScript, Vite, React Router shell & API/error contract (`items`, `fieldErrors` map) | 0 | `frontend/package.json`, `frontend/vite.config.ts`, `frontend/src/App.tsx`, `frontend/src/api/types.ts`, `frontend/src/api/client.ts`, `frontend/src/config/env.ts` | `frontend/src/api/client.test.ts` (11 tests) | Passed |
| P0-FE-2: `GET /api/v1/health` view, `/status` diagnostics & `ErrorBoundary` | 0 | `frontend/src/api/health.ts`, `frontend/src/hooks/useHealthCheck.ts`, `frontend/src/components/HealthStatusCard.tsx`, `frontend/src/pages/StatusPage.tsx`, `frontend/src/components/ErrorBoundary.tsx` | `frontend/src/components/HealthStatusCard.test.tsx` (3 tests), `frontend/src/components/ErrorBoundary.test.tsx` (1 test), `frontend/src/App.test.tsx` | Passed (offline path; live `200 OK` pending running backend) |
| R1-FE-1: Register (`TENANT`/`OWNER` only), weak password validation & duplicate email (`EMAIL_EXISTS`) handling | 1 | `frontend/src/api/auth.ts`, `frontend/src/pages/RegisterPage.tsx`, `frontend/src/utils/validation.ts` | `frontend/src/pages/AuthPages.test.tsx`, `frontend/src/utils/validation.test.ts` | Passed (mocked API; live browser auth pending backend CSRF cookie filter) |
| R1-FE-2: Login (`401`/`403`/`429`), logout, `/auth/me` session provider & `401`/`403` route guards | 1 | `frontend/src/auth/AuthContext.tsx`, `frontend/src/auth/context.ts`, `frontend/src/auth/useAuth.ts`, `frontend/src/components/ProtectedRoute.tsx`, `frontend/src/pages/LoginPage.tsx`, `frontend/src/pages/AccountPage.tsx` | `frontend/src/pages/AuthPages.test.tsx`, `frontend/src/App.test.tsx` | Passed (mocked API) |
| R2-FE-1: Owner create/edit/archive/submit listings & `PUBLISHED` → `PENDING` re-review notice | 2 | `frontend/src/api/properties.ts`, `frontend/src/components/PropertyForm.tsx`, `frontend/src/pages/OwnerPropertiesPage.tsx`, `frontend/src/pages/OwnerPropertyEditorPage.tsx` | `frontend/src/pages/PropertyWorkflows.test.tsx`, `frontend/src/utils/validation.test.ts` | Passed (mocked API) |
| R2-FE-2: Owner ownership guard (`403`) & unpublished `404` privacy handling | 2 | `frontend/src/pages/OwnerPropertyEditorPage.tsx`, `frontend/src/pages/PropertyDetailPage.tsx`, `frontend/src/pages/HomePage.tsx` | `frontend/src/pages/PropertyWorkflows.test.tsx` (`blocks owner from editing another owner listing`, `shows 404 message on private/missing listing detail page`) | Passed (mocked API) |
| R2-FE-3: Image upload client validation (JPEG/PNG, `<= 5 MB`, `<= 8`) & `FormData` upload | 2 | `frontend/src/components/ImageUploader.tsx`, `frontend/src/api/properties.ts`, `frontend/src/utils/validation.ts` | `frontend/src/utils/validation.test.ts`, `frontend/src/api/client.test.ts` (`omits Content-Type for FormData uploads`) | Passed (mocked API) |
| R2-FE-4: Admin review queue & `APPROVE`/`REJECT` actions | 2 | `frontend/src/pages/AdminPropertiesPage.tsx`, `frontend/src/pages/PropertyDetailPage.tsx` | `frontend/src/pages/PropertyWorkflows.test.tsx` (`allows admin to approve a PENDING listing in the review queue`) | Passed (mocked API) |
| R3: Search filters, sorting, favourites (`origin/suthakaran-a`, not yet in `main`) | 3 | — | — | Not started |
| R4: Requests and leases | 4 | — | — | Not started |
| R5: Payments | 5 | — | — | Not started |
| R6: Administration (user suspension, audit log, counts) | 6 | — | — | Not started |
