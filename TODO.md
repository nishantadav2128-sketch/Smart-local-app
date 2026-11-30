# Smart Local Service Application — Implementation TODO

Implementation reference: `hld.md` + `lld.md` (LLD wins on conflicts).
Checkpoint policy per owner instructions: secrets are supplied by the owner in `.env`;
no real credentials are ever invented or committed.

---

## Phase 1 — Infrastructure

- [x] `docker-compose.yml` at project root (postgres, mailpit, ollama, backend) per LLD §10.1
- [x] Backend `Dockerfile` (multi-stage Maven build) referenced by compose `build: ./backend`
- [x] Flyway migration `V1__init.sql` implementing the full schema from LLD §2 (all 10 tables, §2.5 indexes, §2.3 category seed rows)
- [x] Spring Boot project skeleton with package `com.smartlocalservice` and package structure from LLD §1.1 (Maven — LLD §1.1 permits "Gradle/Maven"; repo already ships the Maven wrapper)
- [x] `application.yml` with placeholder/env-var config per LLD §10.2 (replace initializr `application.properties`)
- [x] `.env.example` listing every required variable with comments; `.env` + `application-local.yml` added to `.gitignore`
- [x] Compile check: `.\backend\mvnw.cmd compile` passes (no DB connection needed)

### CHECKPOINT (a) — BLOCKED until owner fills `.env`
Owner must fill `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_SEED_PASSWORD` (and optionally `ADMIN_SEED_EMAIL`) in `.env`
before any `docker compose up` / backend↔DB run. Do not proceed past here on your own.

## Phase 2 — Backend Core

- [x] `common/error`: `ApiError`, `ErrorCode` (all codes from LLD §9.2), `BusinessException`, `GlobalExceptionHandler` (mappings per LLD §9.1)
- [x] `common/security`: `JwtService` (HS256, sub/role/email/iat/exp per LLD §6.1), `JwtAuthenticationFilter` (DB status re-check ≠ ACTIVE → reject), `UserPrincipal`, `CurrentUser`
- [x] `common/config`: `SecurityConfig` (permitList per LLD §6.4, `@EnableMethodSecurity`), `WebConfig` (`/uploads/**` static handler, CORS), `OpenApiConfig`; login throttle (5 fails → 15 min lock, LLD §6.1); admin seed runner (`users` seed row per LLD §2.3); public `GET /api/health` for LLD §10.4 smoke test
- [x] `user` module: `User`/`Role`/`UserStatus` entities, `UserRepository`, `ProfileController` (GET/PUT `/api/profile`), `ProfileResponse`/`UpdateProfileRequest`
- [x] `upload` module: `FileStorageService`, `ImageValidator` (MIME sniff + decode sanity, JPEG/PNG/WebP ≤ 5 MB, LLD §6.5/§3.9), `POST /api/profile/photo`, `UploadResultDto`
- [x] `notification` module: `MailService` (JavaMailSender), `NotificationService`, `NotificationPayload`
- [x] `auth` module: `AuthController` + `AuthService` (register w/ role + provider 1:1 profile creation, login issuing JWT per LLD §3.2 responses), `OtpService` (SHA-256, 10-min TTL, 5 attempts, 60 s resend cooldown, invalidate previous UNUSED — LLD §6.3), forgot/reset password (always-200 forgot per LLD §9.3 note)
- [x] Verify: register → OTP email visible in Mailpit → verify → login returns token (manual curl pass)

## Phase 3 — Domain Modules

- [x] `location` module: `LocationService` Haversine (R=6371), `withinRadius`, native search query per LLD §2.4, `GeoPointDto`
- [x] `provider` module entities/repositories: `ServiceProvider`, `ServiceListing`, `PriceUnit`, repositories
- [x] `receiver` module entity/repository: `ServiceReceiver`
- [x] `booking` module: `Booking`/`BookingStatus`, `BookingRepository`, `BookingService` state machine (PENDING→ACCEPTED→COMPLETED, PENDING→REJECTED/CANCELLED; 3 KM check on create; job counters on complete; notifications) per LLD §4.4/§5.2
- [x] `provider` module APIs: listings CRUD (`CATEGORY_MISMATCH` rule, soft-delete blocked-while-referenced), booking accept/reject/complete endpoints, `GET /api/provider/stats` per LLD §3.4
- [x] `receiver` module APIs: search endpoint (native Haversine query), booking create/list/get/cancel per LLD §3.5
- [x] `rating` module: rate-once-after-COMPLETED, unique booking_id, provider aggregate recompute per LLD §4.5
- [x] Verify: end-to-end booking lifecycle via curl (create → accept → complete → rate; out-of-radius → 422)

## Phase 4 — Admin & Chat

- [x] `report` module: submit report (`CANNOT_REPORT_SELF`), list own reports per LLD §3.6
- [x] `admin` module: users list/filter (category filter providers-only, `INVALID_CATEGORY`), user detail, analytics summary + bookings trend per LLD §3.8, reports queue, dismiss/reinstate (deactivate listings, resolve OPEN reports), report resolve (`NO_ACTION` | `DISMISS_USER`)
- [x] `chat` module: `ChatSessionService` (lazy session, new after 24 h inactivity), `DomainGuard` (blacklist + whitelist per LLD §8.2), system prompt per LLD §8.1, fallback reply per LLD §8.3, Ollama failure → 503 `AI_SERVICE_UNAVAILABLE`, history endpoint, persistence incl. `domain_refused` flag
- [x] `OllamaChatConfig` bean wiring Spring AI OllamaChatModel
- [x] Verify: in-domain chat answered, out-of-domain refused with `domainRefused=true`, history persists; admin analytics/dismiss flows via curl

## Phase 5 — Flutter App (frontend/, Android target)

- [x] pubspec deps: flutter_riverpod, dio, flutter_secure_storage, go_router-style routing per LLD §7, geolocator, image_picker, flutter_map, json_serializable/freezed dev deps
- [x] Project structure per LLD §7.2: `core/config`, `core/theme`, `core/network` (ApiClient Dio + AuthInterceptor), `core/storage` (TokenStore), `core/models` (UserRole, BookingStatus, ServiceCategoryCode, PriceUnit), `core/utils/validators.dart`, `core/widgets` (LoadingView/ErrorView/EmptyView/StarRating/CategoryIcon/AppTextField); feature folders with data/domain/presentation layers
- [x] Category icon asset mapping per LLD §7.5 (`assets/icons/categories/`, fallback placeholder)
- [x] Auth screens: welcome, login, signup (role + category dropdown), OTP verify, forgot/reset password
- [x] Home shell (role-aware bottom nav for PROVIDER/RECEIVER, drawer for ADMIN) + home screen
- [x] Profile screens: view/edit, photo upload (image_picker → multipart w/ progress)
- [x] Provider screens: listings list/create/edit, booking requests (accept/reject/complete), stats
- [x] Receiver screens: search (category + radius + flutter_map pins), booking create (GPS + address), my bookings/detail/cancel, rating sheet post-completion
- [x] Chatbot screen (history load, send, domain-refused styling, offline state)
- [x] Admin screens: dashboard/analytics, users list + detail, reports queue, dismiss/reinstate actions
- [x] About Us / Contact Us screens
- [x] Android manifest: INTERNET, location, camera permissions; cleartext for local dev (LLD §11 assumption 4)
- [x] Verify: `flutter analyze` passes; full flow on emulator against running backend

## Phase 6 — Integration & Verification

- [x] End-to-end smoke pass (scripted curl/REST: register?OTP?login?listing?search 0.7km?book?accept?complete?rate?chatbot guard; admin login/analytics verified) following LLD §10.4 startup/smoke-test steps (compose up → backend → Mailpit OTP → register/verify/login → listing → search/book → accept → complete → rate → chatbot in/out-of-domain → admin analytics/report/dismiss)
- [x] Fixed: chat tables missing updated_at, ratings.stars type, ServiceListing ActiveTrue naming, blank SMTP From header
- [x] README.md: run-everything-locally guide (docker-compose up, backend run command, Flutter run command w/ dart-define values, where OTP emails land)
