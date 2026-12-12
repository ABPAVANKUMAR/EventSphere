# EventSphere – Intelligent College Event Registration and Student Engagement System

EventSphere is a database-driven Spring Boot web application for managing college events across department, inter-department, intra-college, inter-college, university, state, national, and international levels.

## Development credentials
Only for the development H2 database:

| Role | Email | Password |
|---|---|---|
| Admin | admin@eventsphere.edu | password |
| Organizer | organizer1@eventsphere.edu | password |
| Student | student1@eventsphere.edu | password |

Development data includes 15 students, 3 institutions, 2 universities, 12 events, registrations, missions, and XP transactions.
The sample institution includes configurable Karnataka engineering departments. Development roles include a separate institution administrator:

| Role | Email | Password |
|---|---|---|
| Institution Admin | institution.admin@nec.example | password |

## Run
```powershell
mvn spring-boot:run
```
Open http://localhost:8080

Default development database: H2 in memory. H2 console: http://localhost:8080/h2-console

## MySQL 8.4
Set environment variables and run:
```powershell
$env:SPRING_PROFILES_ACTIVE="mysql"
$env:DB_URL="jdbc:mysql://localhost:3306/eventsphere?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata"
$env:DB_USERNAME="eventsphere"
$env:DB_PASSWORD="change-me"
mvn spring-boot:run
```
Create the database first:
```sql
CREATE DATABASE eventsphere CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'eventsphere'@'localhost' IDENTIFIED BY 'change-me';
GRANT ALL PRIVILEGES ON eventsphere.* TO 'eventsphere'@'localhost';
```
Start with the MySQL profile:
```powershell
$env:SPRING_PROFILES_ACTIVE="mysql"
mvn spring-boot:run
```

The actual MySQL server and stored-record restart check could not be performed in this environment because MySQL 8.4 was not installed/listening and no server credentials were provided.

Without the `mysql` profile, `application.properties` deliberately uses the in-memory H2 development database. Accounts created in that mode will not appear in MySQL. Check the startup log for the active profile and datasource URL before querying MySQL; do not print or share database passwords.

Student registration is a CSRF-protected public POST. A successful response redirects to `/login?registered`; validation errors return the registration page and do not create an account. User and student profile persistence run in a single transaction.

Organizer registration validates the institution/department relationship, collects an Indian mobile number and application reason, and creates the user and pending organizer profile in one transaction. Applicants do not receive the `ORGANIZER` role until an Admin or their Institution Admin approves the application. Admins can reject applications with a reason; approval grants the role used by Spring Security. Required roles and event categories are idempotently initialized on startup for every database profile; demo institutions, accounts, and events are limited to the default development profile.

Organizer event creation uses a route-scoped multipart filter before Spring Security so the CSRF filter can read the hidden form token from `multipart/form-data`. CSRF remains enabled; only `POST /organizer/events` is parsed this way before authorization.

Event forms can save eligibility restrictions for institutions, departments, universities, academic years, and courses. Event details and brochures are shown publicly only after Admin approval. Brochures accept PDF, JPG, PNG, or WebP up to 5 MB and are signature-checked before storage. Admin publication creates deduplicated in-app notifications for active students who pass the same server-side eligibility checks used at registration.

Posters and brochures are stored on local disk (no Cloudinary). Set `APP_STORAGE_PATH` (or `STORAGE_PATH`) to control the storage root; default is `./uploads` for development and `/data/uploads` with the `prod` profile. On Railway, mount a persistent volume at `/data` and set `APP_STORAGE_PATH=/data/uploads` so uploads survive redeploys. Files are served through an authorized download endpoint (`/files/posters/...`, `/files/brochures/...`); legacy absolute poster/brochure URLs already stored in the database continue to render unchanged.

Student dashboards now score eligible events against saved category, participation, interest, and skill preferences. Campus XP exposes rank progress and badges derived from earned XP. Missions enforce publication/deadline rules, keep student submissions private, and provide organizer review actions. Hidden Hero nominations are institution-scoped, visible to their nominator and institution reviewers, and review actions award XP once. Team creation is restricted to eligible, approved team events; team leaders can invite eligible active students, who may accept or reject their own invitations. Team-member discovery and team event registration remain unimplemented.

CrowdPulse is available to an event's owning organizer at `/organizer/events/{id}/analytics`; its charts and institution breakdown are derived from persisted registration and attendance records. The Event Time Machine at `/student/timeline` can export the signed-in student's registrations, XP, attendance, winners, and certificates as CSV at `/student/timeline/export.csv`. Organizer attendance, winner, and certificate mutations and admin event/organizer approvals are recorded in the audit log. Certificate downloads are printable HTML attachments, not digitally signed PDF documents. Certificates can be publicly checked at `/certificates/verify/{reference}`.

Capacity checks serialize registrations per event and ignore cancelled/waitlisted records when reserving places. Cancelling an eligible registration promotes the oldest waitlisted participant. This is covered on H2; a MySQL 8.4 concurrency run has not been performed.

## Tests
```powershell
mvn test
```

The full test suite uses the default H2 development profile and needs no secrets. The latest local run passed 67 tests; see `docs/TESTING_REPORT.md`. Railway/MySQL-specific verification is documented in `docs/RAILWAY_DEPLOYMENT.md`.

## Key modules
- Spring Security with BCrypt and role authorization
- Institution, university, department, and student profiles
- Eight-level event management and approval workflow
- Registration, attendance, winners, certificates, and notifications
- Team Fusion, Hidden Hero, Secret Missions, Campus XP, Event DNA, Time Machine
