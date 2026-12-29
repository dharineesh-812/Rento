# Rento Frontend (Phases 0–2)

React + TypeScript + Vite + React Router frontend for **Rento**, aligned to the backend contracts in `origin/main` (`1132e3b`: Phase 0 Foundation, Phase 1 Accounts, Phase 2 Listings & Image Uploads).

This branch (`dharineesh-812`) covers the **frontend scope only**; `/backend`, MySQL 8, and Flyway migrations live on `origin/main` / collaborator branch.

## Prerequisites

- Node.js 22+ (tested with `v24.16.0`)
- npm 10+ (tested with `11.13.0`)
- Backend running on `http://localhost:8080` (optional for offline UI/unit checks; required for live API calls)

## Setup

```powershell
cd frontend
Copy-Item .env.example .env
npm install
npm run dev
```

> Never commit `.env`. Commit only `.env.example`.

## Environment Variables

| Variable | Default | Purpose |
| --- | --- | --- |
| `VITE_API_BASE_URL` | *(empty)* | Optional API origin override. Leave empty in local development to proxy `/api` through Vite. |
| `VITE_API_PROXY_TARGET` | `http://localhost:8080` | Backend server target used by the Vite dev server proxy for `/api` requests. |

## Scripts

| Command | Description |
| --- | --- |
| `npm run dev` | Start Vite dev server on `http://localhost:5173` |
| `npm run test` | Run Vitest unit and component tests once |
| `npm run lint` | Run ESLint across TypeScript/TSX files |
| `npm run typecheck` | Type-check without emitting files |
| `npm run build` | Type-check and build production bundle to `dist/` |
| `npm run preview` | Serve the production build locally on `http://localhost:4173` |

## Routes (aligned to `origin/main`)

| Route | Access | Purpose |
| --- | --- | --- |
| `/` | Public | Paginated listings (`PUBLISHED` for public/Tenant, own for Owner, all for Admin) |
| `/properties/:id` | Public (if `PUBLISHED`) / Owning Owner / Admin | Full listing details, image gallery, owner edit shortcut, admin approve/reject for `PENDING` |
| `/login` | Public | Email/password login (`POST /api/v1/auth/login`) |
| `/register` | Public | Self-registration for `TENANT` or `OWNER` only (`POST /api/v1/auth/register`) |
| `/account` | Authenticated | Current user profile & sign out (`GET /api/v1/auth/me`, `POST /api/v1/auth/logout`) |
| `/owner/properties` | `OWNER` | Manage own listings, submit `DRAFT`/`REJECTED` for review, archive |
| `/owner/properties/new` | `OWNER` | Create a new `DRAFT` listing (`POST /api/v1/properties`) |
| `/owner/properties/:id/edit` | Owning `OWNER` | Edit details (warns when editing `PUBLISHED` returns it to `PENDING`), upload up to 8 JPEG/PNG photos (`<= 5 MB`), submit/archive |
| `/admin/properties` | `ADMIN` | Review queue with page-level status tabs and `APPROVE`/`REJECT` actions |
| `/status` | Public | Live `GET /api/v1/health` check and aligned API contract snapshot |

## Backend Contract Notes (`origin/main`)

- **Error envelope (`ApiError`):** `{ code, message, fieldErrors: Record<string, string> }` (client also normalizes array-shaped `fieldErrors`).
- **Pagination (`PageResponse<T>`):** `{ items, page, size, totalElements, totalPages }` (zero-indexed `page`).
- **Auth cookie:** `rento_auth` (HttpOnly, SameSite=Lax), sent automatically via `credentials: "include"`.
- **CSRF header:** `X-XSRF-TOKEN` sent on mutating requests when the `XSRF-TOKEN` cookie is present.
  - *Backend SPA integration note:* `SecurityConfig` currently configures `CookieCsrfTokenRepository.withHttpOnlyFalse()` without a filter/endpoint that emits the deferred `XSRF-TOKEN` cookie on `GET` requests or disables BREACH masking (`CsrfTokenRequestAttributeHandler`). Add a `CsrfCookieFilter` + SPA handler (or `GET /api/v1/auth/csrf`) on the backend before live browser `POST`/`PUT` smoke testing.
