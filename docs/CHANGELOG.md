# Changelog

## 2026-12-13 — Organizer Create Event completion (prominent CTA, full form, confirmation, My Events, admin modification/postponement)

- Root cause: create route existed but was inconspicuous and incomplete (no end date,
  registration-open, hybrid mode, contact fields, or preview; no My Events page or
  organizer Notifications/Profile/Brochures pages; weak validation; duplicate submits possible).
- Dashboard: prominent **+ CREATE NEW EVENT** CTAs; shared organizer sidebar
  (Dashboard/Create/My Events/Brochures/Notifications/Profile/Logout).
- Create/Edit forms: grouped, labelled sections incl. schedule end date, registration
  opening, offline/online/hybrid mode, contact email/phone; brochure component reused;
  three real actions — Save as Draft, Preview Event (validated, not persisted),
  Submit for Admin Approval — with strict server-side validation and submission-token
  duplicate protection; submit endpoint now guards by status.
- Confirmation page: exact submitted message, `ES-APP-{id}` reference, submission
  timestamp (`submittedAt`), status and 4-step progress tracker.
- New My Events page with brochure/approval status, submission dates and
  Draft/Pending/Approved/Published/Requires Modification/Postponed/Rejected filters;
  organizer Brochures, Notifications (mark-read) and Profile pages.
- Admin: Request modifications (`REQUIRES_MODIFICATION`) and Recommend postponement
  (`POSTPONED`) decisions with required reasons, notifications and audit; admins cannot
  review/approve their own events. Additive schema only (`end_date`, `hybrid`,
  `submitted_at`, `review_note`, `submission_token`).
- Tests: +`OrganizerCreateEventWorkflowTest` (7) covering the full login → create →
  draft/preview/submit → confirmation → admin modification/postpone/approve workflow
  plus ownership/role/self-approval guards.

## 2026-12-13 — Event Brochure Management System (versioned upload, admin correction, student viewer)

- New `event_brochures` metadata/versioning (original/stored filename, MIME, size,
  uploader, timestamps, status, correction reason, reviewer) on the existing local
  `FileStorageService` (5 MB, content-type + magic-byte validation, UUID names).
- Organizer: brochure/poster section on create/edit forms with filename/size feedback,
  dedicated brochure page (`/organizer/events/{id}/brochure`) with preview, download,
  replace/remove and version history; corrected uploads accepted while a correction
  is outstanding on a pending event. Owner-only.
- Admin: brochure panel in Event Approval Management (preview/download/embedded PDF),
  “Request corrected brochure” (reason required, organizer notified + audited);
  event approval approves the pending brochure and is blocked while a correction
  is outstanding.
- Serving: `APPROVED` brochures of public events are student-accessible (inline or
  `?download=true` attachment); pending/corrected/superseded/removed versions are
  owner/admin only. Student event pages gain an “OFFICIAL EVENT BROCHURE” embedded
  viewer with the clean empty-state message. Legacy brochure URLs keep working.
- Also fixed a pre-existing `event-edit.html` date-pattern bug (`T` unquoted).
- Tests: +`BrochureWorkflowTest` (5) covering upload → admin preview → correction →
  blocked approval → corrected v2 → approve+publish → student view/download,
  non-owner upload rejection, spoofed/executable rejection, and the empty state.

## 2026-12-13 — UI/UX transformation (design system, role dashboards, Admin Event Approval Management)

- Design system: role accent tokens/pills (student, organizer, admin, institution),
  active-nav + sidebar highlighting, shared footer with Bootstrap confirm dialog
  (`data-confirm`, native fallback), scroll-reveal and counters — all
  `prefers-reduced-motion`-aware.
- Dashboards rebuilt per role: student hero/quick-actions/recent activity; organizer
  live/pending/attention counts + lifecycle runbook + inline rejection reasons;
  admin hero + pending-approval alert + verify/toggle confirmations.
- New **Admin Event Approval Management** page (`GET /admin/events/approvals`, ADMIN-only):
  queue counts, full event metadata, preview, approve / reject-with-reason reusing the
  existing POST endpoints; reject now requires `PENDING_APPROVAL` too; decisions redirect
  back to the workspace with flash feedback. Recent approved/rejected tables.
- Animated category event cards via shared `fragments :: eventCard(e, seatsLeft)`
  (landing, discovery, recommendations) with drifting gradient posters, date/category
  chips, shine sweep and seat bars; event detail banner + registered/seats-left
  (`registeredCount` model attribute) upgraded to match.
- Tests: +`AdminEventApprovalPageTest` (5); full suite 98 → 103, all passing
  (`mvn clean test`). See `docs/FEATURE_AUDIT.md`; new `docs/DEMO_GUIDE.md` walkthrough.

## 2026-12-13 — Ultimate completion pass (cross-college eligibility, Event QR Pass, Achievement Passport)

- `allowExternalCollegeParticipants` (additive): organizer setting in create/edit forms;
  backend-enforced in `EventEligibilityService` for department/intra-college/university/state
  scopes; INTER_COLLEGE/NATIONAL/INTERNATIONAL always permit external colleges; explicit
  eligibility lists still apply. Badges on cards and event detail.
- New event categories: Research, Coding Competition, Robotics, Artificial Intelligence, Management (+ CSS themes).
- Event QR Pass: HMAC-signed pass codes (`EVENT_QR_SECRET`, ephemeral fallback), student QR on
  My Registrations, organizer scan check-in with duplicate detection, XP/audit/notification.
- Digital Achievement Passport: opt-in public profile (`StudentProfile.publicProfile`, additive);
  private passports 404; no email/phone exposed.
- Landing: hero search, real platform counters (animated, reduced-motion aware), category chips,
  How EventSphere Works. Admin: university verification endpoint + `/admin/audit-log` page.
- Notifications on certificate issuance and verified attendance.
- Fixed flaky dev-seeder/catalogue university-code race (`VTU`/`DU`) by making `DataInitializer.univ()` idempotent.
- Tests: 85 → 98, all passing. See `docs/FEATURE_AUDIT.md`.

## 2026-12-13 — Premium multi-university experience

- Design system: CSS variables, glass navbar, animated-gradient hero, category-themed
  event banners/cards (Technical/Hackathon/Cultural/Sports/Workshop/Entrepreneurship via
  `data-category`), verified badges, reduced-motion support. Role-aware dropdown navigation
  for all four roles (incl. multi-role users) with category shortcuts.
- University catalogue: 20 genuine Indian universities seeded idempotently
  (`UniversityCatalogueInitializer`, `verified=false`, official websites; BCU/KSOU/JNTUK verified via web). New `University.state` (additive).
  Enhanced `/universities` (search/state/affiliation counts) and new `/universities/{id}` profiles.
- Institution directory: search + university/state/city/type/verified filters with pagination.
- Institution verification workflow: `verifiedBy`/`verifiedAt` (additive), admin-only
  `POST /admin/institutions/{id}/verify` with audit log; admin dashboard management table.
  BGS College of Engineering and Technology exists unverified in the dev seed for demonstration;
  in production the platform admin verifies the existing record via this workflow (no duplicate created).
- Certificate Centre: `/student/certificates` aggregates all of a student's certificates
  (any organizing institution). `Certificate.issuedBy` (additive, set on issuance).
  QR codes (ZXing) on the public verification page and downloadable certificate.
- Public `/leaderboard`: top students, colleges and universities by verified Campus XP (JPQL aggregates).
- Explore Events: category/university/state filters, registration deadline and live seat counts.
- Tests: 74 → 85, all passing (`mvn clean test`, `mvn clean package`).

## 2026-12-12 — Production stabilization (Cloudinary removal, approval source-of-truth, lifecycle, Railway)

- **Removed Cloudinary entirely** (dependency, config, upload service). New
  `FileStorageService` stores posters/brochures on local disk / Railway volume
  (`APP_STORAGE_PATH`, default `./uploads` dev, `/data/uploads` prod) with the same
  5 MB limit and magic-byte validation; UUID filenames; traversal-safe paths.
  New `FileController` serves files only for public events / owner / admin.
  Legacy absolute poster/brochure URLs in the database still render.
  The app now boots with zero file-storage secrets (previously failed fast without
  `CLOUDINARY_*`).
- **Organizer approval:** added explicit `OrganizerProfile.status`
  (PENDING/APPROVED/REJECTED) as the single source of truth, kept in sync with the
  legacy boolean + ORGANIZER role. Idempotent startup backfill migrates existing rows.
  `OwnershipService` and approval flows use the status.
- **Event lifecycle:** added PUBLISHED, REGISTRATION_OPEN, REGISTRATION_CLOSED, COMPLETED
  statuses with `isPublic()`/`isRegisterable()` helpers; organizer publish / open /
  close / complete / cancel actions; registration and public listings use the helpers.
  Existing statuses and URLs unchanged (PENDING_APPROVAL = submitted, APPROVED = public).
- **Organizer event edit:** GET/POST `/organizer/events/{id}/edit` machinery (draft/rejected
  only, optional file replacement, resubmit). Multipart CSRF filter extended to
  `/organizer/events/*` (CSRF still enforced; test updated to match).
- **Security/config:** admin self-deactivation guard; friendly 403/500 handling
  (`error/500.html`); `application-prod.properties` (env-driven MySQL incl. `MYSQL*`
  reference-variable fallback, H2 console off, Thymeleaf cache on);
  Actuator health/info only; Dockerfile + `railway.json` healthcheck; GitHub Actions CI.
- **Tests:** 52 → 67, all passing (`mvn clean package`). New coverage for file storage,
  file-download authorization, organizer status transitions, lifecycle helpers.
  Local end-to-end smoke test (register/login/upload/approve/publish/register) passed 16/16.
- Docs: added PROJECT_AUDIT, IMPLEMENTATION_ROADMAP, ARCHITECTURE, DATABASE_DESIGN,
  SECURITY_REVIEW, TESTING_REPORT, RAILWAY_DEPLOYMENT, USER_GUIDE, CHANGELOG.
