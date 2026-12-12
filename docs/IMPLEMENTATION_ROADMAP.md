# EventSphere — Implementation Roadmap

Phases executed in order; each phase ends with `mvn test` (52 baseline tests must stay green).

| Phase | Scope | Status |
|-------|-------|--------|
| 0 | Audit + roadmap (this doc) | Done — `docs/PROJECT_AUDIT.md` |
| 1 | Remove Cloudinary → `FileStorageService` (magic-byte validation, UUID names, traversal guard) + authorized `/files/**` downloads; legacy absolute URLs still render | Done |
| 2 | Config stabilization: `application-prod.properties` (env-driven MySQL, H2 console off, storage path), Actuator `/health`, `Dockerfile`, `railway.json`, GitHub Actions CI, `.gitignore` for uploads/junk | Done |
| 3 | Organizer approval single source of truth: `OrganizerProfile.status` (PENDING/APPROVED/REJECTED) synced with legacy boolean + role; idempotent startup backfill for existing rows; `OwnershipService` checks status | Done |
| 4 | Event lifecycle: add `PUBLISHED, REGISTRATION_OPEN, REGISTRATION_CLOSED, COMPLETED` (existing `PENDING_APPROVAL` = SUBMITTED, `APPROVED` = admin-approved & public, DB-compatible); organizer publish/open/close/complete/cancel; registration accepts `isRegisterable()` statuses; public lists use `isPublic()` | Done |
| 5 | Organizer event **edit** (GET form + multipart POST); multipart CSRF filter extended to `/organizer/events/*` | Done |
| 6 | Security hardening: admin self-deactivation guard, `error/500` page, `AccessDeniedException` → friendly 403, generic exception → friendly 500 (no stack traces to users) | Done |
| 7 | Tests: file storage (magic bytes, traversal), organizer status transitions, lifecycle guards, RBAC multipart | Done |
| 8 | Docs: ARCHITECTURE, DATABASE_DESIGN, SECURITY_REVIEW, TESTING_REPORT, RAILWAY_DEPLOYMENT, USER_GUIDE, CHANGELOG | Done |
| 9 | Verify: `mvn clean test` + `mvn clean package`, local smoke test (register → login → organizer apply/approve → create event → upload brochure → publish → student register), Railway checklist | Done (local; push triggers Railway deploy) |

## Compatibility guarantees

- No existing URL, role, or enum value removed/renamed. New enum values only.
- Existing Cloudinary `posterUrl`/`brochureUrl` values (absolute https URLs) render unchanged.
- Existing organizer rows backfilled from `approved` boolean; boolean kept in sync.
- Dev profile, seed data, and test credentials unchanged.
