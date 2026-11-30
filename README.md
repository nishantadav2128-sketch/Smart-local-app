# Smart Local Service Application

A hyperlocal services marketplace: verified providers (electrician, mechanic,
plumber, LPG gas, maid, grooming) publish one listing each; receivers search
within a **3 km GPS radius**, book, pay on completion and rate 1-5 stars.
Admins review reports and can suspend/ban users.

Stack: Spring Boot 3.5 (modular monolith) - PostgreSQL 16 + Hibernate ddl-auto
update - JWT - Flutter (Riverpod/Dio/flutter_map) - Brevo HTTP API for OTP
emails (Resend/SMTP fallback).

---

## 0. Prerequisites

| Tool | Version |
|---|---|
| JDK | 21 (`JAVA_HOME` set) |
| Docker Desktop | for the Postgres container |
| Flutter SDK | 3.47.1+ with Android toolchain |

## 1. Configuration

Defaults live in **`backend/src/main/resources/application.yml`**, but secrets
come from environment variables: `APP_JWT_SECRET`, `APP_ADMIN_SEED_PASSWORD`,
`BREVO_API_KEY`, `APP_MAIL_FROM`, plus `SPRING_DATASOURCE_URL`,
`SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` for Render. Set
`APP_EMAIL_PROVIDER=brevo` and verify `APP_MAIL_FROM` as a Brevo single sender.
`APP_EMAIL_PROVIDER=resend` uses `RESEND_API_KEY`; `APP_EMAIL_PROVIDER=smtp`
uses `SPRING_MAIL_USERNAME` and `SPRING_MAIL_PASSWORD`. No `.env` file is used.

## 2. Infrastructure

```powershell
docker start smart-local-postgres   # Postgres 16 on localhost:5432
```

## 3. Backend

```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.12"
.\mvnw.cmd spring-boot:run
# or without Maven: java -cp "target\classes;$((gc target\cp.txt -Raw))"
#                    com.smartlocalservice.SmartLocalServiceApplication
```

* Hibernate `ddl-auto: update` creates the schema on first boot; admin and category rows are seeded at startup.
* Health: http://localhost:8080/api/health -> `{"status":"UP"}`
* Swagger: http://localhost:8080/swagger-ui.html

Tests: `.\mvnw.cmd test` (58 unit tests).

## 4. Flutter app

```powershell
cd frontend
flutter pub get
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/api   # emulator
# real device: use your PC's LAN IP instead of 10.0.2.2
```

Windows needs **Developer Mode** ON once for plugin symlinks:
Settings -> Privacy & security -> For developers.

Smoke flow: sign up as PROVIDER (category + GPS) -> OTP arrives by real email ->
verify -> log in -> create listing -> RECEIVER account -> Search -> book within
3 km -> provider accepts & completes -> receiver rates.
Admin login uses the seeded admin credentials.

## 5. Project layout

```
backend/src/main/java/com/smartlocalservice/
  common/{error,security,config,domain,dto}
  auth/ user/ upload/ notification/
  provider/ receiver/ booking/ location/ rating/
  report/ admin/
backend/src/main/resources/db/migration/V1__init.sql
frontend/lib/
  core/{config,theme,network,storage,providers,models,utils,widgets}
  features/{auth,home,profile,provider,receiver,admin,misc}
docker-compose.yml   # optional full-container profile
```

## 6. API contract quick reference

All endpoints are prefixed `/api`. Errors return
`{ "code": "...", "message": "...", "status": n }` (lld.md §9.2). Photos are
served from `/uploads/**` at the server root. Full details: `hld.md`, `lld.md`.
