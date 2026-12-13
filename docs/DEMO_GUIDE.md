# EventSphere — Demo Guide

A 10-minute guided tour for judges, professors and new organizers. Use the seeded
dev accounts locally (see `README.md`), or the production site as a student.

## 0. Landing (2 min) — `/`

- Hero search across events; animated platform counters (institutions, universities,
  live events, registrations) — they respect reduced-motion settings.
- Category chips (Technical, Hackathon, Cultural, Sports, Robotics, Research…) and
  featured event cards with animated category posters, date chips and seat bars.
- Scroll: “How EventSphere works” (Discover → QR check-in → XP/certificates).

## 1. Discovery & eligibility (2 min) — `/events`

- Filter by level (Department → International), category, university, institution,
  mode, city/state. Cards show live seats-left and “External colleges welcome” where set.
- Open an event: animated banner, verified-institution badge, registered/seats-left,
  eligibility note, poster/brochure, Register button.
- “OFFICIAL EVENT BROCHURE” shows the admin-approved brochure embedded inline
  with View/Download — or “Brochure not available for this event yet.”

## 2. Student journey (3 min) — register as a student

1. Complete Student Profile (Event DNA: interests, skills, preferred categories).
2. Register for an event you are eligible for → **My Registrations** shows your
   signed **Event QR Pass**.
3. Dashboard (`/student`) shows XP, alerts, certificates, recent registrations and
   personalized Event DNA recommendations.
4. Certificate Centre (`/student/certificates`) and opt-in public **Achievement
   Passport** (`/passport/{id}`) — private profiles return 404 on purpose.

## 3. Organizer journey (2 min)

1. Apply / sign in as an approved organizer → Organizer Dashboard shows live,
   pending and “needs attention” counts.
2. Create an event (try Hackathon + “allow external college participants”), submit → status `PENDING_APPROVAL`.
3. Event day: Manage → Attendance → paste/scan a student’s QR code (duplicate-safe, +50 XP).
4. Issue certificates; students are notified in-app.
5. Brochure: on the create form’s “EVENT BROCHURE & DOCUMENTS” section attach a PDF
   (optional). Later, Organizer → Brochure per event shows versions and previews.

## 4. Admin approval (2 min) — the headline workflow

1. Sign in as admin → Admin Dashboard shows a pending-approvals alert.
2. Open **Event Approvals** (`/admin/events/approvals`): queue counts, per-event
   organizer/institution/university/date/venue/capacity/fee/deadline, and a public
   preview link.
3. **Approve and publish** (confirm dialog) → eligible students are notified;
   the queue updates in place.
4. **Reject** with a required reason → the organizer sees it inline on their
   dashboard and can Edit & resubmit.
5. Brochure review: in the same card, preview/download the organizer’s brochure
   (embedded PDF preview). **Request corrected brochure** with a reason → approval
   is blocked; the organizer uploads a corrected version (Organizer → Brochure,
   version history preserved); approve again and the brochure is approved with the event.
6. Also demonstrate: Organizer applications review, Institution/University
   verification (verified badge + audit log entry at `/admin/audit-log`).

## 5. Trust & verification (1 min)

- `/universities`, `/institutions` directories with real filters.
- `/leaderboard` by Campus XP (students, colleges, universities).
- Public certificate verification by reference (QR on the certificate page).

## Demo accounts (local seed)

| Role | Email | Password |
|---|---|---|
| Admin | admin@eventsphere.edu | password |
| Organizer | organizer1@eventsphere.edu | password |
| Student | student1@eventsphere.edu | password |

Production: set `EVENT_QR_SECRET` in Railway so QR passes survive restarts.
