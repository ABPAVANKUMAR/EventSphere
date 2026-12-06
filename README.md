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

Organizer registration validates the institution/department relationship, creates the user and organizer profile in one transaction, and leaves new organizers pending approval. Required roles and event categories are idempotently initialized on startup for every database profile; demo institutions, accounts, and events are limited to the default development profile.

Organizer event creation uses a route-scoped multipart filter before Spring Security so the CSRF filter can read the hidden form token from `multipart/form-data`. CSRF remains enabled; only `POST /organizer/events` is parsed this way before authorization.

Cloudinary uploads require `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, and `CLOUDINARY_API_SECRET`. Tests that start the full application context but do not upload files can use non-production placeholder values for these variables.

## Tests
```powershell
mvn test
```

## Key modules
- Spring Security with BCrypt and role authorization
- Institution, university, department, and student profiles
- Eight-level event management and approval workflow
- Registration, attendance, winners, certificates, and notifications
- Team Fusion, Hidden Hero, Secret Missions, Campus XP, Event DNA, Time Machine
