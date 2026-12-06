# Database Schema

Core tables:

- users, roles, user_roles
- universities, institutions, departments
- student_profile, organizer_profile (including application and rejection reasons)
- event_category, event
- registration, team, team_member
- attendance, winner
- xp_transaction, badge, student_badge
- hero_nomination, mission, mission_completion
- notification (optional event reference and unique publication deduplication key), certificate

Database constraints include unique user emails, unique institution codes, unique registration per event/student, unique attendance per event/student, unique team membership, and unique non-null notification deduplication keys. The new organizer-reason fields, nullable notification event reference, and nullable deduplication key are additive; existing rows need no backfill, and a unique index permits multiple `NULL` values. The notification message column only widens. Hibernate is configured with `ddl-auto=update`; before production rollout, verify its generated MySQL DDL against the live schema and a restorable backup. No production migration has been run.
