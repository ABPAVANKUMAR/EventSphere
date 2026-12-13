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
