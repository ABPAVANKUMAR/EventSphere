# EventSphere — Security Review (2026-12-12)

Reviewed: authentication, authorization, CSRF, file upload/download, IDOR, error handling,
configuration secrets. No critical/high issues remain open after this change set.

## Verified controls

- Passwords: BCrypt (`BCryptPasswordEncoder`, strength 10 default); never logged or exposed.
- Authorization: URL rules per role (`/admin/**`, `/institution/**`, `/organizer/**`,
  `/student/**`) plus service-level ownership checks (`OwnershipService`, institution scope).
  Unapproved organizers have no ORGANIZER role and `status != APPROVED` blocks organizer APIs.
- CSRF: enabled on all POSTs. Multipart event create/edit still requires a valid token
  (pre-security `MultipartFilter` only parses the form so CSRF can read it). Covered by
  `SecurityAuthorizationTest` (multipart POST without CSRF → 403).
- File uploads: extension derived from validated content type, magic-byte signature check,
  5 MB cap, UUID filenames, traversal-safe resolution, no executable types.
- File downloads: `/files/**` is permit-all at the filter level but `FileController` authorizes
  per event (public events only, else owner/admin). Unknown keys → 404.
- Eligibility, capacity, duplicate registration, XP idempotency enforced server-side.
- Admins cannot deactivate their own account (self-lockout guard).
- Errors: friendly 400/403/404/500 pages; unexpected exceptions logged server-side only.
- Headers: frame-options SAMEORIGIN, nosniff default; H2 console disabled outside dev;
  Actuator exposes only `health,info` (details hidden), health permit-all for Railway.
- Secrets: all credentials via env vars; dev seed credentials gated to the dev profile only.

## Residual notes

- `ddl-auto=update` in prod remains (additive-only policy documented in DATABASE_DESIGN.md).
- Session cookies rely on Spring defaults (HttpOnly, SameSite=Lax via framework defaults).
- Rate limiting / account lockout not implemented — recommend adding at the edge if abuse appears.
