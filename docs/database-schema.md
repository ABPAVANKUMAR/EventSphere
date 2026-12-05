# Database Schema

Core tables:

- users, roles, user_roles
- universities, institutions, departments
- student_profile, organizer_profile
- event_category, event
- registration, team, team_member
- attendance, winner
- xp_transaction, badge, student_badge
- hero_nomination, mission, mission_completion
- notification, certificate

Database constraints include unique user emails, unique institution codes, unique registration per event/student, unique attendance per event/student, and unique team membership.
