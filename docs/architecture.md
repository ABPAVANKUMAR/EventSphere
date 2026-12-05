# Architecture

EventSphere follows Spring MVC with JPA persistence and Thymeleaf server-side rendering.

- Controllers handle HTTP and authorization.
- Services implement registration and XP business rules.
- Repositories encapsulate database access.
- Entities model institutions, users, events, registrations, and engagement features.
- Spring Security provides BCrypt authentication and role-based routes.

Development uses H2. Production configuration uses MySQL through environment variables. The UI uses Bootstrap 5 and responsive server-rendered templates.
