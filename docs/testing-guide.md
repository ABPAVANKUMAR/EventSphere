# Testing Guide

Run all tests:

```powershell
mvn test
```

Tests cover Spring context startup and registration deadline and duplicate-registration rules. Add integration tests with `@SpringBootTest` and role checks with `@WithMockUser` for authorization changes.
