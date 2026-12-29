# Frontend Report — Phases 0–2 (Aligned to `origin/main`)

- **Branch:** `dharineesh-812`
- **Aligned backend ref:** `origin/main` at `1132e3b` (`Add Phase 2 listings and image upload backend`)
- **Date:** 2026-12-29
- **Scope:** Frontend only (no `/backend` or database migration edits on this branch).
- **Git status:** Uncommitted and unpushed per `docs/blueprint.md` Section 1.

## 1. Scope Delivered

### Phase 0 Contract Alignment
- Aligned `PageResponse<T>` from `content` to **`items`** to match `backend/src/main/java/com/rento/api/PageResponse.java`.
- Updated `StatusPage` documentation to reflect `ApiError` (`fieldErrors` map), `PageResponse` (`items`), `rento_auth` HttpOnly cookie, `X-XSRF-TOKEN`, and OpenAPI (`/api/v1/swagger-ui.html`).
- Added `resolveAssetUrl()` in `src/config/env.ts` so `/api/v1/properties/{id}/images/{imageId}` resolves safely across proxy and explicit-origin modes while rejecting unsafe schemes.
- Added `toFieldErrorMap()` in `src/api/client.ts` for inline form error rendering.

### Phase 1: Accounts (R1)
- Added `src/api/auth.ts` (`registerUser`, `loginUser`, `logoutUser`, `fetchCurrentUser`).
- Added `AuthProvider` (`src/auth/AuthContext.tsx`, `src/auth/context.ts`, `src/auth/useAuth.ts`) checking `GET /api/v1/auth/me` on load with clean `401` handling.
- Added `ProtectedRoute` redirecting unauthenticated users to `/login` (with safe relative `from` redirect) and rendering a `403 Access denied` screen when a signed-in user lacks the required role.
- Built `/login`, `/register` (exposes **Tenant** and **Owner** only — never `ADMIN`, live password checklist matching `@Pattern` `^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,72}$`, maps `409 EMAIL_EXISTS` and `400 VALIDATION_ERROR` `fieldErrors`, surfaces `401`/`403`/`429`), and `/account`.
- Updated `Layout` navigation to adapt to guest / `TENANT` / `OWNER` / `ADMIN` with a mobile toggle menu (`aria-expanded`, `aria-controls`).

### Phase 2: Listings & Admin Review (R2)
- Added `src/api/properties.ts` covering `GET /properties`, `GET /properties/{id}`, `POST /properties`, `PUT /properties/{id}`, `POST /properties/{id}/submit`, `POST /properties/{id}/archive`, `POST /properties/{id}/images` (`FormData`), and `POST /admin/properties/{id}/decision`.
- Built public `/` listings gallery (paginated via `PageResponse.items`, role-aware banner for Owner/Admin), `/properties/:id` detail view (gallery selector, INR pricing/deposit, UTC timestamps, owner edit shortcut, admin inline approve/reject on `PENDING`, `404` privacy screen).
- Built Owner workspace: `/owner/properties` (status badges, inline submit/archive confirmation without `window.confirm()`), `/owner/properties/new`, and `/owner/properties/:id/edit` (ownership `403` guard, `PUBLISHED` → `PENDING` re-review warning, `ARCHIVED` read-only mode, `ImageUploader` enforcing JPEG/PNG, `<= 5 MB`, `<= 8` photos).
- Built Admin review queue: `/admin/properties` with page-level status tabs (clearly labeled as current-page filter since server-side search filters arrive in Phase 3) and `Approve`/`Reject` actions on `PENDING` listings.

### Strictly excluded
- No Phase 3 search filters/favourites (in `origin/suthakaran-a`, not yet merged into `origin/main`).
- No Phase 4–6 features (requests, leases, payments, admin user suspension/audit logs).
- No mock listings/users bundled into production code.

## 2. Files and Migrations Changed

- **Migrations changed:** None (backend owned on `origin/main`).
- **Updated:** `frontend/README.md`, `frontend/src/config/env.ts`, `frontend/src/api/types.ts`, `frontend/src/api/client.ts`, `frontend/src/api/client.test.ts`, `frontend/src/components/Layout.tsx`, `frontend/src/pages/HomePage.tsx`, `frontend/src/pages/StatusPage.tsx`, `frontend/src/App.tsx`, `frontend/src/App.test.tsx`, `frontend/src/styles/global.css`, `docs/traceability.md`.
- **Added:** `frontend/src/api/auth.ts`, `frontend/src/api/properties.ts`, `frontend/src/auth/{context.ts,AuthContext.tsx,useAuth.ts}`, `frontend/src/utils/{format.ts,validation.ts,validation.test.ts}`, `frontend/src/components/{AlertBanner.tsx,ImageUploader.tsx,Pagination.tsx,PropertyCard.tsx,PropertyForm.tsx,ProtectedRoute.tsx,StatusBadge.tsx}`, `frontend/src/pages/{AccountPage.tsx,AdminPropertiesPage.tsx,AuthPages.test.tsx,LoginPage.tsx,OwnerPropertiesPage.tsx,OwnerPropertyEditorPage.tsx,PropertyDetailPage.tsx,PropertyWorkflows.test.tsx,RegisterPage.tsx}`, `docs/reports/frontend-phase-1-2.md`.

## 3. Commands Run and Actual Results

| Command | Result |
| --- | --- |
| `git fetch origin` | Fetched `origin/main` (`1132e3b`) and `origin/suthakaran-a` (`27f4ff5`) |
| `npm run typecheck` (`tsc -b --noEmit`) | Passed (exit 0) |
| `npm run lint` (`eslint .`) | Passed — **0 errors, 0 warnings** (after moving `AuthContext` into `src/auth/context.ts`) |
| `npm run test` (`vitest run`) | **7 test files passed, 31/31 tests passed** in 5.82s (after scoping duplicate `Log in` link query in `App.test.tsx`) |
| `npm run build` (`tsc -b && vite build`) | Passed (159ms before CSS fix; rebuilt cleanly after mobile nav `flex: 0 0 100%` fix) |
| Browser check (`http://localhost:5173`) | Verified desktop (`1280×800`) `/`, `/register` (Tenant/Owner only, weak password error, live checklist), `/login` (required field errors), `/account` redirect to `/login`, `/status` (`ApiError` & `PageResponse.items`), and mobile (`390×844`) menu toggle & zero horizontal overflow (`maxRight=375.2px <= 390px`). No unexpected console errors (only expected `HTTP 502` / StrictMode abort from offline port 8080 backend). Fixed minor mobile expanded-nav wrap (`flex: 0 0 100%` in `global.css`). |

### Not run
- Live end-to-end tests against a running Spring Boot + MySQL 8 backend (Maven not installed locally and `/backend` is on `origin/main`).
- Playwright E2E suite (scheduled for Phase 7).

## 4. Security Checks

- `safeNextPath()` in `LoginPage.tsx` permits only relative single-slash paths (`/` and not `//`), preventing open redirects.
- Self-registration exposes `TENANT` and `OWNER` only (never `ADMIN`).
- Protected routes guard `OWNER`/`ADMIN` screens and show explicit `403` when unauthorized; owner editor also checks `property.ownerId !== user.id`.
- `resolveAssetUrl()` allows only relative `/` paths or `http(s)` URLs.
- Image uploads validate MIME (`image/jpeg`, `image/png`), non-empty size, and `<= 5 MB` limit client-side while relying on backend magic-byte validation.
- No `.env` or secrets committed; no `dangerouslySetInnerHTML`, `innerHTML`, or `eval`.
- `FormData` omits manual `Content-Type` so browsers attach safe multipart boundaries.

## 5. Unresolved Issues / Backend Integration Risks

1. **Spring Security 6 SPA CSRF caveat (important for live browser testing):** `origin/main:backend/src/main/java/com/rento/config/SecurityConfig.java` sets `CookieCsrfTokenRepository.withHttpOnlyFalse()` without a filter/endpoint that forces the deferred `XSRF-TOKEN` cookie onto `GET` responses or a `CsrfTokenRequestAttributeHandler` for SPA headers. MockMvc `.with(csrf())` tests pass, but real browser `POST`/`PUT` calls from React will likely get `403 FORBIDDEN` until the backend adds a `CsrfCookieFilter` + SPA handler (or `GET /api/v1/auth/csrf`).
2. **Backend branch sync:** `docs/traceability.md` and `docs/reports/phase-0.md` exist on both branches; reconcile when merging `dharineesh-812` and `main`.
3. **Mobile nav re-check:** The `flex: 0 0 100%` fix in `global.css` was rebuilt cleanly; spot-check the open mobile menu drawer on the next live run.
4. **Phase 3 not yet in `main`:** `origin/suthakaran-a` (`27f4ff5`) has Phase 3 backend code, which was intentionally **not** built here because the request asked to match `main`.

## 6. Next Step

Pending owner approval:
- Confirm backend CSRF cookie setup on `main` and run a live full-stack smoke test (`backend` on `:8080` + `frontend` on `:5173`).
- Once approved, either merge `dharineesh-812` → `main` (and commit/push) or pull Phase 3 into `main` to start the Phase 3 search filters & favourites UI.
