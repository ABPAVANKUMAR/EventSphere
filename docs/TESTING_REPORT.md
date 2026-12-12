# EventSphere — Testing Report (2026-12-12)

All results below were actually executed locally (Java 25.0.5, Maven 3.10.2, Windows).

## Automated tests — `mvn clean package`

**67 tests run, 0 failures, 0 errors** (52 pre-existing + 15 new):

| Suite | Tests |
|---|---|
| EventSphereApplicationTest | 1 |
| PrototypeIncrementIntegrationTest | 4 |
| StudentRegistrationWorkflowTest | 16 |
| SecurityAuthorizationTest (RBAC, CSRF, multipart filter) | 9 |
| EventEligibilityServiceTest | 9 |
| RegistrationServiceTest | 5 |
| FileStorageServiceTest (new: magic bytes, size, traversal, empty) | 6 |
| OrganizerApprovalStatusTest (new: approve/reject/status, lifecycle helpers) | 5 |
| FileControllerTest (new: public vs draft file access) | 4 |
| CampusXPServiceTest, CrowdPulseServiceTest, EventRecommendationServiceTest, EventPublicationNotificationServiceTest, InstitutionScopeServiceTest | 8 |

No Cloudinary placeholder env vars are needed anymore — the suite boots with zero secrets.

## Local smoke test (packaged jar, H2 dev profile, storage in temp dir)

16/16 steps passed: actuator health 200; organizer/admin/student login; student → organizer
403; organizer creates event with PDF brochure via multipart+CSRF (redirect to success);
unapproved event 404 publicly; admin approves; public detail shows brochure; brochure
downloads with PDF bytes; student registers; duplicate registration rejected; organizer
publish + open-registration succeed; event remains public.

## Not verified locally

- MySQL 8.4–specific persistence/concurrency (no local MySQL server here).
- Railway redeploy after push (see RAILWAY_DEPLOYMENT.md checklist).
