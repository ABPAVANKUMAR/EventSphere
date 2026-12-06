# Testing Guide

Run the complete local H2 regression suite:

```powershell
$env:CLOUDINARY_CLOUD_NAME="placeholder"
$env:CLOUDINARY_API_KEY="placeholder"
$env:CLOUDINARY_API_SECRET="placeholder"
mvn clean test
```

The suite uses the default in-memory H2 profile. The latest full local run passed 52 tests, covering application startup, role-based access and CSRF, student registration, organizer and institution-admin approval, institution isolation, event eligibility, registration capacity and waitlists, notifications, and the advanced feature services.

Run a focused test class when iterating:

```powershell
mvn "-Dtest=PrototypeIncrementIntegrationTest" test
```

These tests do not verify Railway, production MySQL migrations or concurrency, or real Cloudinary uploads. Do not use test or development configuration to modify production data.
