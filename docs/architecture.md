# EventSphere — Architecture

Spring Boot 3.5.7 / Java 25 monolith: Thymeleaf server-rendered UI, Spring Security
(form login, BCrypt), Spring Data JPA over MySQL 8.4 in production (H2 for dev/tests).

## Layers

- `controller/` — HTTP only: `PublicController`, `StudentController`, `OrganizerController`,
  `AdminController`, `InstitutionController`, `FileController` (authorized file downloads),
  `GlobalExceptionHandler` (friendly 400/403/404/500).
- `service/` — business rules: `RegistrationService` (capacity/waitlist, row-locked),
  `EventEligibilityService` (Smart Eligibility), `EventRecommendationService` (Event DNA,
  rule-based), `CampusXPService`/`XPService` (idempotent XP), `CrowdPulseService`,
  `OrganizerApprovalService`, `OwnershipService` (IDOR guards), `FileStorageService`.
- `entity/` + `repository/` — JPA entities and Spring Data repositories (DTOs only for
  registration forms; server-rendered views use entities under read-only service boundaries).
- `config/` — `SecurityConfig`, seeders (`DataInitializer` dev-only, `ReferenceDataInitializer`
  all profiles), `OrganizerStatusBackfill` (idempotent status migration).

## Key flows

- **Organizer onboarding:** register → `OrganizerProfile.status=PENDING` (no ORGANIZER role) →
  admin/institution-admin approve (`status=APPROVED` + role, transactional) or reject with reason.
  `status` is the source of truth; legacy `approved` boolean is kept in sync.
- **Events:** DRAFT → PENDING_APPROVAL (submitted) → APPROVED (admin-approved, public) →
  PUBLISHED → REGISTRATION_OPEN → REGISTRATION_CLOSED → COMPLETED; CANCELLED from organizer.
  `EventStatus.isPublic()/isRegisterable()` centralize visibility rules.
- **Files:** `FileStorageService` validates type/size/magic bytes, stores under
  `app.storage.path` (`posters/`, `brochures/`, UUID names). `FileController` serves files only
  for public events, the owning organizer, or admins. Legacy absolute URLs still render.
- **Multipart + CSRF:** a route-scoped `MultipartFilter` registered at highest precedence for
  `/organizer/events` and `/organizer/events/*` lets the CSRF filter read the token. CSRF stays on.

See also `docs/PROJECT_AUDIT.md` and `docs/IMPLEMENTATION_ROADMAP.md`.
