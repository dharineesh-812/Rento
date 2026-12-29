# Rento

Repository setup for **Rento** — a rental homes web platform where owners list homes and tenants search, request, and manage rentals.

No full application features have been implemented yet. Phase 0 frontend foundation lives in [frontend/](frontend/README.md); backend (`/backend`) is owned on the collaborator's branch. See [docs/blueprint.md](docs/blueprint.md) for the single-source-of-truth project blueprint, architecture, data model, business rules, and phase plan (starting at Phase 0).

## Collaboration & Branching Workflow

Both contributors work on separate branches and **do not commit directly to `main`**.

| Contributor | Branch |
| --- | --- |
| `dharineesh-812` | `dharineesh-812` |
| Collaborator | Create your own branch from `main` (e.g., `git checkout -b <your-github-username>`) |

When the project is ready to integrate, open a Pull Request from your branch into `main`.

### Collaborator Quick Start

```bash
git clone https://github.com/dharineesh-812/Rento.git
cd Rento
git checkout -b <your-github-username>
git push -u origin <your-github-username>
```

## Working Rules

- Read `docs/blueprint.md` before starting any phase.
- Work one phase at a time starting from Phase 0.
- Keep secrets in environment variables only; commit only `.env.example`.
- All changes stay on each contributor's own branch until merged into `main`.
