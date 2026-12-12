# EventSphere — Database Design

MySQL 8.4 (prod) / H2 MySQL-mode (dev+tests). Hibernate `ddl-auto=update` is used with
**additive-only** schema changes; never drop/recreate production tables.

## Core tables

- `users` (unique email), `user_roles`, `roles` (ADMIN, INSTITUTION_ADMIN, ORGANIZER, STUDENT)
- `student_profile`, `organizer_profile`, `institution_admin_profile`
- `institution`, `university`, `department`, `event_category`
- `event` + eligibility join tables (`event_eligible_institutions/departments/universities/courses/academic_years`)
- `registration` (unique event+student, unique reference), `attendance`, `winner`, `certificate`
- `team`, `team_member`, `team_invitation`
- `mission`, `mission_completion`, `xp_transaction` (unique reward key per student), `badge`, `student_badge`
- `notification` (unique `dedupe_key`), `hero_nomination`, `audit_log`

## Constraints & indexes

Unique: user email, role name, registration (event, student), registration reference,
notification dedupe key, organizer/user one-to-one links. Indexes on event date/status
windows and registration status. Capacity checks use pessimistic row locks
(`findByIdForUpdate`) to serialize concurrent registrations.

## This change set (additive, prod-safe)

- `organizer_profile.status` VARCHAR(20) nullable enum (PENDING/APPROVED/REJECTED).
  `OrganizerStatusBackfill` fills NULLs from the legacy `approved` flag + rejection reason
  on startup (all profiles, transactional, idempotent). The boolean remains as a synced mirror.
- `EventStatus` gained PUBLISHED, REGISTRATION_OPEN, REGISTRATION_CLOSED, COMPLETED values
  (stored as strings — no column change, existing rows unaffected).
- `poster_url`/`brochure_url` now hold storage keys (`posters/<uuid>.jpg`) for new uploads;
  pre-existing absolute https URLs are untouched and still rendered directly.

## Future migration path

Introduce Flyway with a baseline at the current production schema before any destructive
change; until then keep `ddl-auto=update` (configurable via `SPRING_JPA_DDL_AUTO` in prod).
