# EventSphere — Railway Deployment

Platform: Railway (app service + MySQL service). This change set keeps the existing
services and database; it adds a Dockerfile build, a `prod` profile, a healthcheck,
and volume-backed file storage. **Pushing to `main` triggers a redeploy.**

## App service configuration

| Setting | Value |
|---|---|
| Builder | Dockerfile (`railway.json` → `Dockerfile`, copies `target/*.jar`) |
| Healthcheck | `/actuator/health` (300s timeout) |
| Port | `$PORT` (Railway-injected; app default 8080) |
| Profile | `SPRING_PROFILES_ACTIVE=prod` |

Build note: the Dockerfile expects a prebuilt jar. Either (a) build the jar in CI first,
or (b) switch the Railway builder to Nixpacks/Railpack with Maven so Railway builds from
source. The committed `railway.json` uses Docker; if your Railway service is configured
for Nixpacks, keep that setting — the app itself is unchanged either way. Do not deploy
the Dockerfile until `target/eventsphere-1.0.0.jar` exists in the build context.

## Environment variables (app service)

Required (values from the linked MySQL service reference variables):

- Option A (recommended): `DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata`, `DB_USERNAME=${{MySQL.MYSQLUSER}}`, `DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}`
- Option B: leave `DB_URL` unset and set nothing else — the prod profile builds the JDBC URL
  from `MYSQLHOST/MYSQLPORT/MYSQLDATABASE/MYSQLUSER/MYSQLPASSWORD` reference variables.

Plus:

- `SPRING_PROFILES_ACTIVE=prod`
- `APP_STORAGE_PATH=/data/uploads` (see volume below)
- `PORT` is injected by Railway automatically.

`CLOUDINARY_*` variables are no longer needed and can be removed.
`SPRING_JPA_DDL_AUTO` defaults to `update` (additive schema evolution only).

## Persistent volume (required for uploads)

Railway containers have ephemeral filesystems. Create a volume on the app service mounted
at `/data` and set `APP_STORAGE_PATH=/data/uploads`. Without a volume, new posters/brochures
are lost on redeploy (existing DB rows pointing at old Cloudinary URLs are unaffected).

## Pre-deploy checklist

1. `mvn clean package` green locally (67 tests).
2. Confirm MySQL reference variables exist on the app service; no secrets in git.
3. Confirm volume mounted at `/data`; `APP_STORAGE_PATH` set.
4. Push to `main`; watch deploy logs for `Started EventSphereApplication` and DB connection.
5. Smoke test production: `/` 200, `/login`, log in as admin (existing accounts preserved),
   create an event with brochure (organizer), verify download, register as student.
6. Verify `/actuator/health` returns `{"status":"UP"}`.

Existing domain (verify before relying on it): https://passionate-endurance-production-06816556.up.railway.app
