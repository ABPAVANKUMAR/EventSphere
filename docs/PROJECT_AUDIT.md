# EventSphere — Project Audit (2026-12-12)

Verified against source, `pom.xml`, config, templates, tests, git history, and the live
Railway deployment. Baseline: `mvn test` = **52 tests pass** (Java 25.0.5, Maven 3.10.2,
Spring Boot 3.5.7). Live site `passionate-endurance-production-06816556.up.railway.app`
returned HTTP 200 for `/` and `/login` at audit time.

## Working features (verified in code + tests)

- Auth: BCrypt, duplicate-email prevention, role authorization (`/admin/**`, `/institution/**`,
  `/organizer/**`, `/student/**`), CSRF enabled, custom 400/403/404 pages.
- Student + organizer registration (transactional, validated DTOs); organizer starts PENDING,
  gains `ORGANIZER` role only on approval (`OrganizerApprovalService`); rejection requires reason.
- Events: 8 levels, organizer create-as-draft/submit, admin approve/reject with notifications
  to eligible students, public visibility only after approval, multipart CSRF pre-filter on
  `POST /organizer/events` (CSRF kept enabled).
- Registration: server-side Smart Eligibility (`EventEligibilityService`), capacity with
  waitlist + promotion on cancel, row-lock serialization, duplicate-registration unique constraint.
- Standout features present and DB-backed: Event DNA recommendations, Campus XP (idempotent
  reward keys), Team Fusion (create/invite/accept/reject), Hidden Hero, Secret Missions,
  Event Time Machine (`/student/timeline` + CSV export), CrowdPulse analytics (owner-only).
- Notifications with dedupe keys; audit log for admin/organizer mutations; certificates with
  public verification page. Ownership/IDOR checks via `OwnershipService`.

## Defects / gaps found

| # | Severity | Finding |
|---|----------|---------|
| 1 | **Critical (deploy)** | App **fails to start** without `CLOUDINARY_*` env vars: `CloudinaryConfig` throws `IllegalStateException`. Tests need placeholder secrets just to boot. Mandated replacement: local/volume file storage, no Cloudinary. |
| 2 | **High** | No `application-prod.properties`, no `Dockerfile`, no `railway.json`, no CI workflow. If Railway sets `SPRING_PROFILES_ACTIVE=prod` there is no prod config; base `application.properties` silently falls back to in-memory H2 and enables the H2 console. |
| 3 | **High** | Organizer approval has **two sources of truth**: `OrganizerProfile.approved` boolean + `ORGANIZER` role. Historical bug class (profile exists, `approved=false`). No explicit PENDING/APPROVED/REJECTED status. |
| 4 | Medium | Event lifecycle incomplete vs spec: only `DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, CANCELLED`. No publish/open/close/complete transitions; no organizer event **edit** endpoint at all. |
| 5 | Medium | Multipart CSRF filter covers only `POST /organizer/events`; any future edit-upload route would 403. |
| 6 | Medium | `AdminController.toggleUser` can deactivate the acting admin (self-lockout). No guard. |
| 7 | Medium | No `error/500.html`; unhandled exceptions fall to generic handler without a friendly page; `AccessDeniedException` not handled in `GlobalExceptionHandler`. |
| 8 | Medium | File display assumes absolute URLs (`posterUrl`/`brochureUrl` used raw in templates). Local-storage keys need an authorized download endpoint; legacy Cloudinary URLs in prod DB must keep rendering. |
| 9 | Low | `spring.jpa.hibernate.ddl-auto=update` in all profiles — acceptable only because changes are additive; must be documented/configurable for prod. Thymeleaf cache disabled everywhere. |
| 10 | Low | Repo junk untracked: `OrganizerController.java.backup`, `HashPassword.*`, `classpath.txt`, `project-structure.txt`. No `.github/` CI. |
| 11 | Low | `RegistrationService` dual-constructor (null eligibility path) — latent misuse risk. |
| 12 | Low | Dev-only credentials in README (`password`) — dev profile only, but must never seed in prod (already gated by `@Profile("default")`). |

## Security review summary

BCrypt ✓, CSRF on (never disabled) ✓, role checks server-side ✓, eligibility server-side ✓,
file magic-byte validation ✓ (to be preserved in new storage service), Thymeleaf escaping
(no `th:utext`) ✓, no secrets in source ✓ (all env-based). To fix: H2 console in prod (done via
profile), self-deactivation guard, `/actuator/health` permit-only health exposure.

## Database summary

MySQL 8.4 in prod (`mysql` profile), H2 for dev/tests. Unique constraints on user email,
registration (event, student), notification dedupe key, XP reward key (via service check).
Indexes exist on event dates/status. All schema changes in this work are **additive**
(new nullable columns / enum values with `EnumType.STRING`) so existing prod data is preserved.

## Deployment summary

Railway app + MySQL services, port from `$PORT` (8080 default). Missing: Dockerfile,
`railway.json` healthcheck, prod profile, persistent volume config for uploads
(container FS is ephemeral). See `docs/RAILWAY_DEPLOYMENT.md`.
