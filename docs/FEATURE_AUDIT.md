# EventSphere — Feature Audit (2026-12-13)

Baseline before this change set: 85 tests (one flaky context-load failure traced to a
dev-seeder/catalogue race on university code `VTU`/`DU`; fixed deterministically by making
`DataInitializer.univ()` idempotent and renaming the dev-only `DU` code to `DECCAN`).

## Implemented and verified

| Area | State |
|---|---|
| Auth (BCrypt, role normalization, dual-role) | Working; regression-tested |
| Organizer approval (status source-of-truth) | Working |
| Event lifecycle + eligibility (department/college/university/state/national rules) | Working; cross-college flag added this pass |
| Registration (capacity, waitlist, duplicate prevention) | Working |
| Team Fusion, Secret Missions, Hidden Hero, Event DNA, CrowdPulse, Time Machine | Working (pre-existing) |
| Campus XP (idempotent rewards) + student/college/university leaderboards | Working |
| Certificate Centre + QR public verification | Working (this pass: issuedBy) |
| Notifications (in-app, dedupe keys) | Working; certificate-issued + attendance-confirmed added this pass |
| File storage (volume, magic-byte validation, authorized downloads) | Working |
| University catalogue (20) + profiles; institution directory with filters/pagination | Working |
| Institution verification workflow (admin, audit-logged) | Working |

## Added this pass

- `allowExternalCollegeParticipants` organizer setting (create/edit forms, backend eligibility,
  card/detail badges). INTER_COLLEGE/NATIONAL/INTERNATIONAL always permit external colleges;
  explicit eligibility lists still apply even when opened.
- Categories: Research, Coding Competition, Robotics, Artificial Intelligence, Management.
- Event QR Pass: HMAC-signed pass codes (`EVENT_QR_SECRET` env; ephemeral per-boot fallback),
  student QR on My Registrations, organizer scan-to-check-in with duplicate-scan detection,
  XP + audit + notification on first scan.
- Digital Achievement Passport: opt-in (`StudentProfile.publicProfile`) public page;
  private profiles return 404 and no contact data is exposed.
- Landing: hero search, real platform counters with animated count-up JS, category chips,
  How EventSphere Works. Admin: university verification endpoint + audit-log page.
- Notifications for certificate issuance and verified attendance.

## UI/UX transformation pass (2026-12-13, later)

Verified in this pass (`mvn clean test` — see test count in CHANGELOG):

- **Unified design system** (`app.css`, `fragments.html`): role accent tokens
  (student cyan/blue, organizer violet/pink, admin amber/red, institution emerald),
  role pills in the account menu, active-nav highlighting (`app.js`), shared site
  footer with a reusable Bootstrap confirm dialog (`data-confirm` forms, native-confirm
  fallback), scroll-reveal (`data-reveal`) and animated counters — all disabled under
  `prefers-reduced-motion`.
- **Role dashboards rebuilt as distinct workspaces**: student (XP/registrations/alerts/
  certificates stats, quick actions, recent registrations + notifications, Event DNA
  cards), organizer (live/pending/needs-attention counts, lifecycle runbook, inline
  rejection reasons, confirm dialogs on close/complete/cancel), admin (hero, pending
  alert shortcut, verify/toggle confirm dialogs).
- **Admin Event Approval Management** (`GET /admin/events/approvals`): dedicated queue
  page with pending/approved/rejected counts, per-event metadata (organizer, institution,
  university, date, venue, capacity, fee, deadline), public-page preview, approve and
  reject-with-required-reason actions (existing POST endpoints reused), flash feedback,
  and recent-decision tables. Reject now also requires `PENDING_APPROVAL` (parity with
  approve, locked row). Approve/reject redirect back to the workspace. ADMIN-only
  (anonymous 302, student 403) — covered by `AdminEventApprovalPageTest` (5 tests).
- **Animated category event cards**: shared `fragments :: eventCard(e, seatsLeft)` used by
  landing, discovery and student recommendations — drifting category-gradient posters,
  monogram, date chip, category chip, shine sweep on hover/focus, seat-availability bar.
  Event detail banner reuses the same animated poster treatment with status badge,
  verified-institution badge, registered/seats-left figures from the new
  `registeredCount` model attribute.

## Event Brochure Management pass (2026-12-13, later)

Verified end-to-end by `BrochureWorkflowTest` (5 tests):

- **Versioned metadata** (`EventBrochure`, table `event_brochures`): event, version number,
  original filename, stored key (`brochures/<uuid>.<ext>` in the existing local
  FileStorageService), MIME type, file size, uploaded-by, uploaded-at, status
  (`PENDING/APPROVED/CORRECTION_REQUESTED/SUPERSEDED/REMOVED`), correction reason,
  reviewer + reviewed-at. New table is additive under `ddl-auto=update`.
- **Organizer**: dedicated “EVENT BROCHURE & DOCUMENTS” section on create/edit forms
  (filename/size preview via `app.js`), brochure management page
  (`GET/POST /organizer/events/{id}/brochure`, remove at `.../brochure/remove`) with
  preview, download, version history; replace/remove in draft/rejected events via the
  edit form, and corrected-version upload while an event is `PENDING_APPROVAL` with a
  correction outstanding. Uploads are owner-only (OwnershipService) and re-validated
  server-side (5 MB, PDF/JPG/PNG/WebP content-type + magic bytes, UUID storage names —
  executables and spoofed files rejected). Physical files of superseded/removed
  versions are preserved, never served publicly.
- **Admin**: approval workspace shows the current brochure (filename, version, type,
  size, uploader, date, status), Preview/Download, embedded PDF/image preview, and a
  “Request corrected brochure” form (required reason → brochure `CORRECTION_REQUESTED`,
  organizer notified in-app, audit entry). Approving an event approves its pending
  brochure together; approval is **blocked (400)** while a correction is outstanding.
- **File serving** (`FileController`): versioned brochures are served inline or as
  `?download=true` attachment (original filename, RFC 5987 encoding); only `APPROVED`
  brochures of public events are anonymous-accessible — pending/correction/superseded/
  removed are owner-or-admin only. Legacy `brochureUrl` files (pre-versioning) keep the
  previous public-if-event-public rule.
- **Student**: “OFFICIAL EVENT BROCHURE” section on every public event page — embedded
  PDF viewer (or image), title, MIME type + size, View/Download buttons, mobile note;
  otherwise exactly “Brochure not available for this event yet.” with no empty viewer.
  Brochure upload remains optional (no category/policy gate implemented).

## Organizer Create Event completion pass (2026-12-13, later)

Root-cause audit: the create route/form existed, but the entry point was an inconspicuous
“Create event” link, the form lacked end-date/registration-open/hybrid/contact/preview,
organizer Notifications/Profile/Brochures pages did not exist, there was no dedicated
My Events page, server validation was minimal, the draft→submit endpoint accepted any
status (duplicate submissions possible), and there were no modification/postponement
admin decisions. All fixed by reusing the existing controllers/entities:

- **Dashboard**: prominent `+ CREATE NEW EVENT` buttons (hero + section + shared sidebar),
  shared `organizerSidebar` fragment (Dashboard, Create, My Events, Brochures,
  Notifications, Profile, Logout) used across organizer pages.
- **Create form** (`event-form.html`): grouped sections (Basic, Schedule incl. start/end
  date + registration opening/deadline, Location incl. offline/online/hybrid mode,
  Level (all 8), Eligibility, Additional incl. contact email/phone) with labelled fields,
  the existing brochure component, submission-token idempotency, and three real actions:
  **Save as Draft**, **Preview Event** (server-validated, renders `organizer-event-preview`
  without persisting), **Submit for Admin Approval**. Strict server-side validation on
  submit/preview (title/description, team sizes, capacity/fee ≥ 0, end ≥ start date,
  single-day end-time after start, registration window ordering vs event end, venue for
  offline/hybrid, meeting link for online/hybrid, contact email format); lenient sanity
  checks for drafts. Edit form gained the same new fields + preview.
- **Confirmation** (`event-submission-success.html`): exact
  “YOUR EVENT APPLICATION HAS BEEN SUBMITTED!” message, event title, application
  reference (`ES-APP-{id}`), submission timestamp (`submittedAt`, new column), current
  status, and a 4-step tracker (Submitted → Admin review → Approved → Published).
- **My Events** (`GET /organizer/events`, new `organizer-events.html`): poster, date,
  brochure status/filename/version, approval status, submission date, review notes, and
  contextual actions; filters with counts — Draft, Pending Approval, Approved, Published,
  Requires Modification (incl. pending brochure corrections), Postponed, Rejected.
  Brochures list (`/organizer/brochures`), Notifications (`/organizer/notifications`
  with mark-read), and Profile (`/organizer/profile` view/update) pages added.
- **Admin decisions**: new `REQUIRES_MODIFICATION` and `POSTPONED` event statuses with
  reason-required “Request modifications” / “Recommend postponement” actions in the
  approval workspace (organizer notified + audited, can edit & resubmit); events remain
  unpublished until approval. Admins are now blocked from approving/rejecting/correcting
  their **own** events (403). Duplicate-submit guard by status on the submit endpoint.
- Schema additions are additive only (`end_date`, `hybrid`, `submitted_at`, `review_note`,
  unique nullable `submission_token`) under `ddl-auto=update`; no data reset.
- Covered by `OrganizerCreateEventWorkflowTest` (7 tests): dashboard/navigation visibility,
  full form, draft + duplicate token, submit + confirmation content, admin visibility,
  modification → edit/resubmit, postponement → resubmit → approve (brochure approved),
  organizer-sees-approval, preview without persistence, invalid-date rejection,
  ownership/role/self-approval guards, student/anonymous denial.

## Known partial / deferred

- Event "hybrid" mode is represented by the existing online flag + venue (no separate enum).
- QR payload is signed but the token travels inside the QR image shown only to the confirmed
  student; scanners paste/scan the code (no camera integration in-page).
- University verification has no per-university verifier metadata (boolean + audit log only).
- No email sending (no mail provider configured) — in-app notifications only, as designed.
- Pre-existing prod university name spellings (e.g. "VISVESVERAIAH…") retained; catalogue
  seeding is code-unique so no duplicates were created.
- BGS College (prod) awaits one admin "Verify institution" click; workflow + audit are live.

## Security notes

No endpoint was made public except GET-only `/passport/**` (self-gated by the opt-in flag)
and existing directory/leaderboard pages. QR tokens are HMAC-SHA256 signed and compared in
constant time; attendance requires a CONFIRMED/APPROVED registration and organizer ownership.
CSRF remains enabled on all POSTs including the scan endpoint.
