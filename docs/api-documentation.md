# Web Routes

Routes are protected by Spring Security role matchers. Mutating forms require CSRF tokens.

## Public
- `/`, `/about`, `/login`
- `/register/student`, `/register/organizer`
- `/events`, `/events/{id}`, `/institutions`, `/universities`
- `/certificates/verify/{reference}`

## Student (`STUDENT`)
- `/student`, `/student/registrations`, `/student/profile`, `/student/xp`
- `/student/teams` and team invitation actions
- `/student/heroes`, `/student/missions`
- `/student/timeline` and `/student/timeline/export.csv`
- `/student/notifications`, `/student/registrations/{id}/cancel`
- `/student/certificates/{reference}/download`

## Organizer (`ORGANIZER`, approved profile required)
- `/organizer`, `/organizer/events/new`, `/organizer/events`
- `/organizer/events/{id}/registrations`, `/organizer/events/{id}/analytics`
- Attendance, winner, certificate, mission, and Hidden Hero review actions under `/organizer/**`

## Institution Admin (`INSTITUTION_ADMIN`, approved institution profile required)
- `/institution`
- `/institution/departments`
- `/institution/organizers/{profileId}/approve` (restricted to the admin's institution)

## Platform Admin (`ADMIN`)
- `/admin`
- Organizer and event approval/rejection actions under `/admin/**`
- User, institution, university, department, and category management under `/admin/**`
