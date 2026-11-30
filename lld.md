# Smart Local Service Application — Low-Level Design (LLD)

| | |
|---|---|
| **Document Type** | Low-Level Design (LLD) — primary implementation reference |
| **Project** | Smart Local Service Application |
| **Target Platform** | Android mobile (Flutter), local deployment |
| **Version** | 1.0 |
| **Related Documents** | HLD (High-Level Design) — `hld.md` |

> **Consistency note:** This document is the direct implementation reference for the HLD. Every structural decision made in `hld.md` is preserved here and cross-referenced (`per HLD §x.y`) rather than re-justified. Where the HLD left an open question, a decision has been made in this LLD and flagged in **§11**.

---

## 1. Module-Level Backend Design

### 1.1 Package / Module Structure

The backend is a **single Spring Boot modular monolith** (per HLD §4.2). One Gradle/Maven module, one JAR, with strict package boundaries. Each feature package is internally layered as `controller → service → repository → domain(entity) → dto → mapper → exception`.

```
com.smartlocalservice
├── SmartLocalServiceApplication.java
├── common/
│   ├── config/
│   │   ├── SecurityConfig.java
│   │   ├── WebConfig.java            # static /uploads resource handler, CORS
│   │   ├── OllamaChatConfig.java     # Spring AI OllamaChatModel bean
│   │   └── OpenApiConfig.java
│   ├── error/
│   │   ├── ApiError.java             # standardized error body
│   │   ├── ErrorCode.java            # enum of machine-readable codes
│   │   ├── GlobalExceptionHandler.java   # @RestControllerAdvice
│   │   └── BusinessException.java    # base for domain exceptions
│   └── security/
│       ├── JwtService.java           # create/parse/validate JWT
│       ├── JwtAuthenticationFilter.java
│       ├── CurrentUser.java          # @AuthenticationPrincipal projection
│       └── UserPrincipal.java        # Spring Security principal (id, role, email)
├── auth/
│   ├── controller/AuthController.java
│   ├── service/AuthService.java, OtpService.java
│   ├── repository/OtpVerificationRepository.java
│   ├── domain/OtpVerification.java
│   ├── dto/RegisterRequest.java, VerifyOtpRequest.java, LoginRequest.java,
│   │        ForgotPasswordRequest.java, ResetPasswordRequest.java,
│   │        AuthResponse.java, LoginResponse.java
│   └── mapper/UserMapper.java
├── user/
│   ├── controller/ProfileController.java
│   ├── service/ProfileService.java
│   ├── repository/UserRepository.java
│   ├── domain/User.java, Role.java, UserStatus.java
│   └── dto/ProfileResponse.java, UpdateProfileRequest.java
├── provider/
│   ├── controller/ProviderController.java
│   ├── service/ListingService.java, ProviderBookingService.java
│   ├── repository/ServiceListingRepository.java, ServiceProviderRepository.java
│   ├── domain/ServiceProvider.java, ServiceListing.java, PriceUnit.java
│   └── dto/ListingRequest.java, ListingResponse.java, ProviderBookingResponse.java
├── receiver/
│   ├── controller/ReceiverController.java
│   ├── service/SearchService.java, ReceiverBookingService.java
│   ├── repository/ServiceReceiverRepository.java
│   ├── domain/ServiceReceiver.java
│   └── dto/SearchRequest.java, SearchResultDto.java, BookingRequest.java,
│   │        BookingResponse.java
├── booking/
│   ├── service/BookingService.java      # shared lifecycle orchestrator
│   ├── repository/BookingRepository.java
│   ├── domain/Booking.java, BookingStatus.java
│   └── dto/BookingStatusDto.java
├── rating/
│   ├── controller/RatingController.java
│   ├── service/RatingService.java
│   ├── repository/RatingRepository.java
│   ├── domain/Rating.java
│   └── dto/RatingRequest.java, RatingResponse.java
├── location/
│   ├── service/LocationService.java     # Haversine / radius check
│   ├── service/GeoSuggestion.java
│   └── dto/GeoPointDto.java
├── report/
│   ├── controller/ReportController.java
│   ├── service/ReportService.java
│   ├── repository/ReportRepository.java
│   ├── domain/Report.java, ReportStatus.java
│   └── dto/ReportRequest.java, ReportResponse.java
├── chat/
│   ├── controller/ChatController.java
│   ├── service/ChatbotService.java, ChatSessionService.java
│   ├── repository/ChatSessionRepository.java, ChatMessageRepository.java
│   ├── domain/ChatSession.java, ChatMessage.java, ChatRole.java
│   └── dto/ChatRequest.java, ChatResponse.java, ChatHistoryItemDto.java
├── admin/
│   ├── controller/AdminController.java
│   ├── service/AdminService.java, AnalyticsService.java
│   ├── dto/AdminUserDto.java, AnalyticsSummaryDto.java,
│   │        ReportReviewRequest.java, DismissUserRequest.java
│   └── mapper/AdminMapper.java
├── upload/
│   ├── service/FileStorageService.java
│   ├── service/ImageValidator.java
│   └── dto/UploadResultDto.java
└── notification/
    ├── service/MailService.java, NotificationService.java
    └── dto/NotificationPayload.java
```

### 1.2 Module Responsibilities & Key Classes

| Module | Responsibilities | Key Classes | Talks to |
|---|---|---|---|
| **auth** | Register (with role + provider geo), OTP issue/verify for register & reset, login issuing JWT. | `AuthController`, `AuthService`, `OtpService`, `OtpVerificationRepository` | `user`, `provider`, `receiver`, `notification`, `common.security` |
| **user** | Own profile read/update, photo path update. | `ProfileController`, `ProfileService`, `UserRepository`, `User` | `upload`, `common.security` |
| **provider** | Listing CRUD; accept/reject/complete bookings; own stats. | `ProviderController`, `ListingService`, `ProviderBookingService`, `ServiceListingRepository` | `booking`, `rating`, `notification`, `location` |
| **receiver** | Search by category + radius; create/view/cancel bookings; rate. | `ReceiverController`, `SearchService`, `ReceiverBookingService` | `location`, `booking`, `rating`, `provider` |
| **booking** | Booking lifecycle state machine; 3 KM validation on create; job counters on completion. | `BookingService`, `BookingRepository`, `Booking` | `location`, `notification`, `provider`, `receiver` |
| **rating** | Create rating (once per booking, only when COMPLETED); recompute provider aggregate. | `RatingController`, `RatingService`, `RatingRepository` | `booking`, `provider` |
| **location** | Haversine distance; radius validation; query filter builders. | `LocationService`, `GeoPointDto` | used by `receiver`, `booking` |
| **report** | Submit reports; list own reports. | `ReportController`, `ReportService`, `ReportRepository` | `admin` |
| **chat** | Chatbot orchestration + domain guard; session/message persistence. | `ChatController`, `ChatbotService`, `ChatSessionService` | `common.config.OllamaChatConfig`, `notification` |
| **admin** | User list/filter/detail; analytics; report review; dismiss/reinstate. | `AdminController`, `AdminService`, `AnalyticsService` | `user`, `provider`, `receiver`, `report`, `booking`, `rating` |
| **upload** | Validate + persist profile photos to `/uploads`, return relative path. | `FileStorageService`, `ImageValidator` | `user` (writes `photo_path`) |
| **notification** | Transactional emails via JavaMailSender; in-app notification feed. | `MailService`, `NotificationService` | external SMTP (Mailpit/GreenMail) |

**Inter-module rule:** modules never access another module's repositories directly; they call its service API. `booking` is the orchestrator for the booking lifecycle; `provider` and `receiver` delegate to it.

### 1.3 Cross-Module Service Calls (dependency graph)

```
auth ──> user, provider, receiver, notification
user ──> upload
provider ──> booking, notification
receiver ──> booking, location, notification
booking ──> location, notification
rating ──> booking, provider
admin ──> user, provider, receiver, report, booking, rating
chat ──> (Spring AI) , common.config
```

---

## 2. Database Schema (PostgreSQL)

### 2.1 Conventions

- PostgreSQL 16 in Docker (per HLD §10). Schema name `smart_service`.
- **IDs:** `BIGSERIAL PRIMARY KEY`.
- **Timestamps:** `TIMESTAMPTZ` with `DEFAULT now()`.
- **Enums:** stored as `VARCHAR` + `CHECK` constraints (easier to evolve than PG enum types for a final-year project).
- **Money:** `NUMERIC(10,2)`.
- **Coordinates:** `DOUBLE PRECISION` (lat/lng). PostGIS is the optional upgrade path (HLD §9.5); v1 uses plain columns + Haversine in SQL (HLD §9.4).
- **Soft dismissal** (decision per HLD open question #4): users are **suspended/banned via `status`**, never hard-deleted, so analytics retain history.
- **Profile photos:** stored as `photo_path` column on `users` (HLD §7 lists `ProfilePhoto` as "may be a column on User"); no separate table in v1.

### 2.2 Tables

#### `users`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| name | VARCHAR(100) | NOT NULL |
| email | VARCHAR(255) | NOT NULL, **UNIQUE** |
| password_hash | VARCHAR(255) | NOT NULL |
| role | VARCHAR(20) | NOT NULL, CHECK IN (`PROVIDER`,`RECEIVER`,`ADMIN`) |
| status | VARCHAR(20) | NOT NULL, DEFAULT `PENDING`, CHECK IN (`PENDING`,`ACTIVE`,`SUSPENDED`,`BANNED`) |
| photo_path | VARCHAR(500) | NULL |
| bio | VARCHAR(1000) | NULL |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| updated_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

#### `service_categories`

| Column | Type | Constraints / Default |
|---|---|---|
| code | VARCHAR(30) | PK (e.g. `ELECTRICIAN`) |
| display_name | VARCHAR(50) | NOT NULL |
| is_active | BOOLEAN | NOT NULL, DEFAULT TRUE |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

> **Icons are NOT stored** here (per HLD §2/§7). The Flutter app maps `code → bundled asset icon` (§7.5 of this LLD).

#### `service_providers`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| user_id | BIGINT | NOT NULL, **UNIQUE**, FK → users(id) ON DELETE CASCADE |
| category | VARCHAR(30) | NOT NULL, FK → service_categories(code) |
| latitude | DOUBLE PRECISION | NOT NULL (static provider location, HLD §11 A3) |
| longitude | DOUBLE PRECISION | NOT NULL |
| address | VARCHAR(500) | NULL |
| service_radius_km | NUMERIC(5,2) | NOT NULL, DEFAULT `3.00` |
| rating_avg | NUMERIC(2,1) | NOT NULL, DEFAULT `0.0` |
| rating_count | INTEGER | NOT NULL, DEFAULT 0 |
| job_count | INTEGER | NOT NULL, DEFAULT 0 |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| updated_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

#### `service_receivers`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| user_id | BIGINT | NOT NULL, **UNIQUE**, FK → users(id) ON DELETE CASCADE |
| services_received_count | INTEGER | NOT NULL, DEFAULT 0 |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| updated_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

#### `service_listings`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| provider_id | BIGINT | NOT NULL, FK → service_providers(id) ON DELETE CASCADE |
| category | VARCHAR(30) | NOT NULL, FK → service_categories(code) |
| title | VARCHAR(120) | NOT NULL |
| description | TEXT | NOT NULL |
| price | NUMERIC(10,2) | NOT NULL, CHECK (price >= 0) |
| price_unit | VARCHAR(20) | NOT NULL, DEFAULT `PER_HOUR`, CHECK IN (`PER_HOUR`,`PER_VISIT`,`PER_DAY`,`FIXED`) |
| is_active | BOOLEAN | NOT NULL, DEFAULT TRUE |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| updated_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

#### `bookings`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| receiver_id | BIGINT | NOT NULL, FK → service_receivers(id) |
| provider_id | BIGINT | NOT NULL, FK → service_providers(id) |
| listing_id | BIGINT | NOT NULL, FK → service_listings(id) |
| status | VARCHAR(20) | NOT NULL, DEFAULT `PENDING`, CHECK IN (`PENDING`,`ACCEPTED`,`REJECTED`,`CANCELLED`,`COMPLETED`) |
| address | VARCHAR(500) | NOT NULL |
| description | TEXT | NOT NULL |
| latitude | DOUBLE PRECISION | NOT NULL (receiver GPS at booking time) |
| longitude | DOUBLE PRECISION | NOT NULL |
| requested_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| responded_at | TIMESTAMPTZ | NULL |
| completed_at | TIMESTAMPTZ | NULL |
| reject_reason | VARCHAR(255) | NULL (decision on HLD open question #6: captured and shown to receiver) |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| updated_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

**State machine:** `PENDING → ACCEPTED → COMPLETED`, `PENDING → REJECTED`, `PENDING → CANCELLED` (receiver cancels before acceptance). Transitions validated in `BookingService`.

#### `ratings`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| booking_id | BIGINT | NOT NULL, **UNIQUE**, FK → bookings(id) ON DELETE CASCADE (one rating per booking → duplicate prevention) |
| receiver_id | BIGINT | NOT NULL, FK → service_receivers(id) |
| provider_id | BIGINT | NOT NULL, FK → service_providers(id) |
| stars | SMALLINT | NOT NULL, CHECK (stars BETWEEN 1 AND 5) |
| comment | VARCHAR(1000) | NULL |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

#### `reports`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| reporter_id | BIGINT | NOT NULL, FK → users(id) |
| target_user_id | BIGINT | NOT NULL, FK → users(id) |
| reason | VARCHAR(1000) | NOT NULL |
| status | VARCHAR(20) | NOT NULL, DEFAULT `OPEN`, CHECK IN (`OPEN`,`RESOLVED`,`DISMISSED`) |
| resolution_note | VARCHAR(500) | NULL |
| resolved_by | BIGINT | NULL, FK → users(id) |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| resolved_at | TIMESTAMPTZ | NULL |

#### `otp_verifications`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| email | VARCHAR(255) | NOT NULL |
| otp_hash | VARCHAR(255) | NOT NULL (SHA-256 hex of the plaintext code) |
| purpose | VARCHAR(20) | NOT NULL, CHECK IN (`REGISTER`,`PASSWORD_RESET`) |
| status | VARCHAR(20) | NOT NULL, DEFAULT `UNUSED`, CHECK IN (`UNUSED`,`VERIFIED`,`EXPIRED`,`CONSUMED`) |
| expires_at | TIMESTAMPTZ | NOT NULL (created_at + 10 min) |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| consumed_at | TIMESTAMPTZ | NULL |
| attempt_count | INTEGER | NOT NULL, DEFAULT 0 |

#### `chat_sessions`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| user_id | BIGINT | NOT NULL, FK → users(id) ON DELETE CASCADE |
| started_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| last_activity_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

#### `chat_messages`

| Column | Type | Constraints / Default |
|---|---|---|
| id | BIGSERIAL | PK |
| session_id | BIGINT | NOT NULL, FK → chat_sessions(id) ON DELETE CASCADE |
| role | VARCHAR(10) | NOT NULL, CHECK IN (`USER`,`BOT`,`SYSTEM`) |
| content | TEXT | NOT NULL |
| domain_refused | BOOLEAN | NOT NULL, DEFAULT FALSE |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |

### 2.3 Seed Data

| Table | Rows |
|---|---|
| service_categories | `ELECTRICIAN`/Electrician, `MECHANIC`/Mechanic, `PLUMBER`/Plumber, `LPG_GAS`/LPG Gas Service, `MAID`/Maid Service, `GROOMING`/Grooming Service (extensible per HLD §7). |
| users | One seed `ADMIN` (email `admin@smartlocal.app`, bcrypt password from env, status `ACTIVE`). |

### 2.4 Location-Based Query Approach (3 KM Radius)

**Decision (per HLD §9.5):** v1 uses the **Haversine formula in SQL**. PostGIS `ST_DWithin` is the documented upgrade path but is not installed in v1.

Example — receiver search: providers of a category within 3 KM of the receiver's GPS point:

```sql
WITH ranked AS (
  SELECT
    sp.id, sp.user_id, u.name, u.photo_path,
    sp.category, sp.rating_avg, sp.rating_count, sp.job_count, sp.service_radius_km,
    sp.latitude, sp.longitude,
    -- Haversine (earth radius 6371 km)
    6371.0 * 2 * ASIN(SQRT(
        POWER(SIN(RADIANS(sp.latitude - :receiverLat) / 2), 2)
      + COS(RADIANS(:receiverLat)) * COS(RADIANS(sp.latitude))
      * POWER(SIN(RADIANS(sp.longitude - :receiverLng) / 2), 2)
    )) AS distance_km
  FROM service_providers sp
  JOIN users u ON u.id = sp.user_id
  WHERE sp.category = :category
    AND u.status = 'ACTIVE'
)
SELECT * FROM ranked
WHERE distance_km <= :radiusKm   -- 3.0
ORDER BY distance_km ASC;
```

Booking-time validation reuses the same formula in `LocationService.withinRadius(providerLat, providerLng, receiverLat, receiverLng, radiusKm)`; if `distance_km > 3.0`, the API returns `422 PROVIDER_OUT_OF_RADIUS`.

### 2.5 Indexing Strategy

| Index | Purpose |
|---|---|
| `users(email)` UNIQUE | login / OTP lookup |
| `users(role, status)` | admin list/filter, active-provider searches |
| `service_providers(user_id)` UNIQUE | profile 1:1 |
| `service_providers(category)` | category search |
| `service_listings(provider_id)` | provider's listings |
| `service_listings(category, is_active)` | receiver search by category |
| `bookings(provider_id, status)` | provider request queue |
| `bookings(receiver_id, status)` | receiver history |
| `ratings(provider_id)` | provider aggregate + profile display |
| `reports(status)` | admin open-queue |
| `otp_verifications(email, purpose, status)` | OTP lookup/validation |
| `chat_messages(session_id, created_at)` | chat history |
| `chat_sessions(user_id)` | lazy session lookup |

> Location search at local scale (hundreds of providers) is fine with a full-table scan; a GiST index (or PostGIS) is the noted upgrade if the provider count grows.

### 2.6 Entity-Relationship Diagram

```mermaid
erDiagram
    users ||--o| service_providers : "extends (1:1)"
    users ||--o| service_receivers : "extends (1:1)"
    users ||--o{ reports : "files / is target of"
    users ||--o{ otp_verifications : "requests"
    users ||--o{ chat_sessions : "chats"
    chat_sessions ||--o{ chat_messages : "contains"
    service_categories ||--o{ service_providers : "classifies"
    service_categories ||--o{ service_listings : "classifies"
    service_providers ||--o{ service_listings : "offers"
    service_providers ||--o{ bookings : "receives"
    service_receivers ||--o{ bookings : "places"
    service_listings ||--o{ bookings : "references"
    bookings ||--o| ratings : "yields (0..1)"
    service_providers ||--o{ ratings : "receives"
    service_receivers ||--o{ ratings : "gives"

    users {
        BIGSERIAL id PK
        VARCHAR name
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR role
        VARCHAR status
        VARCHAR photo_path
        VARCHAR bio
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }
    service_categories {
        VARCHAR code PK
        VARCHAR display_name
        BOOLEAN is_active
    }
    service_providers {
        BIGSERIAL id PK
        BIGINT user_id FK,UK
        VARCHAR category FK
        DOUBLE latitude
        DOUBLE longitude
        VARCHAR address
        NUMERIC service_radius_km
        NUMERIC rating_avg
        INTEGER rating_count
        INTEGER job_count
    }
    service_receivers {
        BIGSERIAL id PK
        BIGINT user_id FK,UK
        INTEGER services_received_count
    }
    service_listings {
        BIGSERIAL id PK
        BIGINT provider_id FK
        VARCHAR category FK
        VARCHAR title
        TEXT description
        NUMERIC price
        VARCHAR price_unit
        BOOLEAN is_active
    }
    bookings {
        BIGSERIAL id PK
        BIGINT receiver_id FK
        BIGINT provider_id FK
        BIGINT listing_id FK
        VARCHAR status
        VARCHAR address
        TEXT description
        DOUBLE latitude
        DOUBLE longitude
        TIMESTAMPTZ requested_at
        TIMESTAMPTZ responded_at
        TIMESTAMPTZ completed_at
        VARCHAR reject_reason
    }
    ratings {
        BIGSERIAL id PK
        BIGINT booking_id FK,UK
        BIGINT receiver_id FK
        BIGINT provider_id FK
        SMALLINT stars
        VARCHAR comment
    }
    reports {
        BIGSERIAL id PK
        BIGINT reporter_id FK
        BIGINT target_user_id FK
        VARCHAR reason
        VARCHAR status
        VARCHAR resolution_note
        BIGINT resolved_by FK
    }
    otp_verifications {
        BIGSERIAL id PK
        VARCHAR email
        VARCHAR otp_hash
        VARCHAR purpose
        VARCHAR status
        TIMESTAMPTZ expires_at
        INTEGER attempt_count
    }
    chat_sessions {
        BIGSERIAL id PK
        BIGINT user_id FK
        TIMESTAMPTZ started_at
        TIMESTAMPTZ last_activity_at
    }
    chat_messages {
        BIGSERIAL id PK
        BIGINT session_id FK
        VARCHAR role
        TEXT content
        BOOLEAN domain_refused
    }
```

---

## 3. REST API Specification

### 3.1 Conventions

- **Base path:** `/api`. Context path `/api` is set in `application.yml`.
- **Content type:** `application/json` (except uploads → `multipart/form-data`).
- **Auth:** `Authorization: Bearer <JWT>` on all endpoints except the public auth ones.
- **Success responses:** resource DTO directly with `200/201` (no envelope).
- **Errors:** standardized body (see §9), never a plain string.
- **Pagination:** query params `page` (0-based) and `size` (default 20, max 100); response `{ "items": [...], "page": n, "size": n, "totalElements": n, "totalPages": n }`.
- **Roles in tables below:** `PUB` public, `PRO` PROVIDER, `REC` RECEIVER, `ADM` ADMIN, `AUTH` any authenticated user.

### 3.2 Auth Module — `/api/auth`

#### `POST /api/auth/register` — PUB

Request:
```json
{
  "name": "Ramesh Kumar",
  "email": "ramesh@example.com",
  "password": "SecurePass123",
  "role": "PROVIDER",
  "category": "ELECTRICIAN",
  "latitude": 12.9715987,
  "longitude": 77.5945627,
  "address": "MG Road, Bengaluru"
}
```
> `category`, `latitude`, `longitude`, `address` required only when `role == PROVIDER` (provider location is static per HLD §11 A3). Receiver registers without them.

Response `201`:
```json
{
  "userId": 42,
  "email": "ramesh@example.com",
  "status": "PENDING",
  "message": "Verification OTP sent to your email"
}
```

Errors: `409 EMAIL_ALREADY_REGISTERED`, `400 VALIDATION_ERROR`, `400 INVALID_CATEGORY`.

#### `POST /api/auth/verify-otp` — PUB

Request:
```json
{
  "email": "ramesh@example.com",
  "otp": "482913",
  "purpose": "REGISTER"
}
```
Response `200`:
```json
{ "message": "Email verified. Account activated." }
```
Errors: `400 OTP_INVALID`, `400 OTP_EXPIRED`, `400 OTP_TOO_MANY_ATTEMPTS`, `404 USER_NOT_FOUND`.

#### `POST /api/auth/login` — PUB

Request:
```json
{ "email": "ramesh@example.com", "password": "SecurePass123" }
```
Response `200`:
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tokenType": "Bearer",
  "expiresInSeconds": 1800,
  "user": {
    "id": 42,
    "name": "Ramesh Kumar",
    "email": "ramesh@example.com",
    "role": "PROVIDER",
    "status": "ACTIVE",
    "photoPath": "/uploads/PROVIDER/42/photo.jpg",
    "category": "ELECTRICIAN"
  }
}
```
Errors: `401 INVALID_CREDENTIALS`, `403 EMAIL_NOT_VERIFIED`, `403 ACCOUNT_DISMISSED` (suspended/banned).

#### `POST /api/auth/forgot-password` — PUB

Request:
```json
{ "email": "ramesh@example.com" }
```
Response `200`:
```json
{ "message": "Password reset OTP sent to your email" }
```
Errors: `404 USER_NOT_FOUND` (deliberately NOT returned if email absent — always `200`; see §9 note).

#### `POST /api/auth/reset-password` — PUB

Request:
```json
{
  "email": "ramesh@example.com",
  "otp": "482913",
  "newPassword": "NewSecurePass456"
}
```
Response `200`:
```json
{ "message": "Password reset successful. You can now login." }
```
Errors: `400 OTP_INVALID`, `400 OTP_EXPIRED`, `400 OTP_TOO_MANY_ATTEMPTS`, `400 VALIDATION_ERROR`.

### 3.3 Profile Module — `/api/profile`

#### `GET /api/profile` — AUTH

Response `200`:
```json
{
  "id": 42,
  "name": "Ramesh Kumar",
  "email": "ramesh@example.com",
  "role": "PROVIDER",
  "status": "ACTIVE",
  "bio": "Licensed electrician, 8 years experience",
  "photoPath": "/uploads/PROVIDER/42/photo.jpg",
  "category": "ELECTRICIAN",
  "latitude": 12.9715987,
  "longitude": 77.5945627,
  "address": "MG Road, Bengaluru",
  "ratingAvg": 4.5,
  "ratingCount": 12,
  "jobCount": 34,
  "servicesReceivedCount": null
}
```
Role-specific fields populated accordingly.

#### `PUT /api/profile` — AUTH

Request:
```json
{
  "name": "Ramesh Kumar",
  "bio": "Updated bio",
  "address": "Indiranagar, Bengaluru",
  "latitude": 12.9719,
  "longitude": 77.6412
}
```
Response `200`: `ProfileResponse` (same shape as above). Errors: `400 VALIDATION_ERROR`.

#### `POST /api/profile/photo` — AUTH, `multipart/form-data`

Form field `file` (JPEG/PNG/WebP, ≤ 5 MB). Response `200`:
```json
{
  "photoPath": "/uploads/PROVIDER/42/photo.jpg",
  "message": "Profile photo updated"
}
```
Errors: `400 INVALID_FILE_TYPE`, `400 FILE_TOO_LARGE`, `400 FILE_CORRUPT`.

> Served back to the app via static handler `GET /uploads/**` → local filesystem (see §10.2).

### 3.4 Provider Module — `/api/provider` (all PRO)

#### `POST /api/provider/listings`

Request:
```json
{
  "category": "ELECTRICIAN",
  "title": "Home wiring & fixture installation",
  "description": "Complete home electrical wiring, switch and fixture installation.",
  "price": 350.00,
  "priceUnit": "PER_VISIT"
}
```
> `category` must equal the provider's own registered category (provider specialization per HLD §5 "must pick category"); otherwise `400 CATEGORY_MISMATCH`.

Response `201`: `ListingResponse`:
```json
{
  "id": 101,
  "category": "ELECTRICIAN",
  "categoryDisplayName": "Electrician",
  "title": "Home wiring & fixture installation",
  "description": "Complete home electrical wiring, switch and fixture installation.",
  "price": 350.00,
  "priceUnit": "PER_VISIT",
  "isActive": true,
  "createdAt": "2026-08-20T10:00:00Z"
}
```
Errors: `400 VALIDATION_ERROR`, `400 INVALID_CATEGORY`, `400 CATEGORY_MISMATCH`.

#### `PUT /api/provider/listings/{id}`

Same body as create (all fields). Response `200`: `ListingResponse`. Errors: `404 LISTING_NOT_FOUND`, `403 NOT_OWNER`.

#### `DELETE /api/provider/listings/{id}`

Response `200`: `{ "message": "Listing deleted" }`. Errors: `404 LISTING_NOT_FOUND`, `403 NOT_OWNER`. (Soft-delete via `is_active=false` recommended; delete blocked while a booking references it.)

#### `GET /api/provider/listings`

Response `200`: `{ "items": [ListingResponse...], ... }` (paginated).

#### `GET /api/provider/bookings?status=PENDING`

Response `200` (paginated):
```json
{
  "items": [
    {
      "id": 501,
      "listingId": 101,
      "listingTitle": "Home wiring & fixture installation",
      "receiverId": 77,
      "receiverName": "Priya Sharma",
      "status": "PENDING",
      "address": "Flat 4B, Sunrise Apartments, Koramangala",
      "description": "Two tube lights stopped working",
      "latitude": 12.975,
      "longitude": 77.58,
      "distanceKm": 1.8,
      "requestedAt": "2026-08-20T11:00:00Z"
    }
  ]
}
```

#### `POST /api/provider/bookings/{id}/accept`

Request: `{}` (empty). Response `200`:
```json
{ "bookingId": 501, "status": "ACCEPTED", "message": "Booking accepted; receiver notified" }
```
Errors: `404 BOOKING_NOT_FOUND`, `403 NOT_PROVIDER_OF_BOOKING`, `409 INVALID_BOOKING_STATE` (not PENDING).

#### `POST /api/provider/bookings/{id}/reject`

Request:
```json
{ "reason": "Materials unavailable this week" }
```
Response `200`:
```json
{ "bookingId": 501, "status": "REJECTED", "message": "Booking rejected; receiver notified" }
```
Errors: same as accept.

#### `POST /api/provider/bookings/{id}/complete`

Request: `{}`. Response `200`:
```json
{ "bookingId": 501, "status": "COMPLETED", "message": "Marked complete; receiver can now rate" }
```
Errors: `409 INVALID_BOOKING_STATE` (must be ACCEPTED).

#### `GET /api/provider/stats`

Response `200`:
```json
{
  "ratingAvg": 4.5,
  "ratingCount": 12,
  "jobCount": 34,
  "pendingBookings": 3,
  "activeListings": 5
}
```

### 3.5 Receiver Module — `/api/receiver` (all REC)

#### `GET /api/receiver/search?category=ELECTRICIAN&lat=12.975&lng=77.58&radiusKm=3.0`

> `category` is required and matches the provider category; because of the §3.4 specialization rule, all listings returned for a category belong to providers registered in that same category. Unknown category → `400 INVALID_CATEGORY`.

Response `200`:
```json
{
  "items": [
    {
      "listingId": 101,
      "listingTitle": "Home wiring & fixture installation",
      "price": 350.00,
      "priceUnit": "PER_VISIT",
      "providerId": 42,
      "providerName": "Ramesh Kumar",
      "providerPhotoPath": "/uploads/PROVIDER/42/photo.jpg",
      "category": "ELECTRICIAN",
      "categoryDisplayName": "Electrician",
      "ratingAvg": 4.5,
      "ratingCount": 12,
      "jobCount": 34,
      "distanceKm": 1.8
    }
  ]
}
```
Errors: `400 VALIDATION_ERROR`, `422 PROVIDER_OUT_OF_RADIUS` (none within radius → `200` with empty `items`).

#### `POST /api/receiver/bookings`

Request:
```json
{
  "listingId": 101,
  "latitude": 12.975,
  "longitude": 77.58,
  "address": "Flat 4B, Sunrise Apartments, Koramangala",
  "description": "Two tube lights stopped working, need replacement"
}
```
Response `201`:
```json
{
  "id": 501,
  "status": "PENDING",
  "providerName": "Ramesh Kumar",
  "distanceKm": 1.8,
  "message": "Booking request sent to provider"
}
```
Errors: `404 LISTING_NOT_FOUND`, `404 PROVIDER_NOT_FOUND`, `422 PROVIDER_OUT_OF_RADIUS`, `409 LISTING_INACTIVE`.

#### `GET /api/receiver/bookings?status=`

Response `200`: paginated `BookingResponse` list (id, status, listing, provider name/photo, address, description, timestamps, rejectReason, distanceKm).

#### `GET /api/receiver/bookings/{id}`

Response `200`: full `BookingResponse`. Errors: `404 BOOKING_NOT_FOUND`, `403 NOT_OWNER`.

#### `POST /api/receiver/bookings/{id}/cancel`

Request: `{}`. Response `200`: `{ "bookingId": 501, "status": "CANCELLED" }`. Errors: `409 INVALID_BOOKING_STATE` (only while PENDING).

#### `POST /api/receiver/bookings/{id}/rating`

Request:
```json
{ "stars": 5, "comment": "Very professional and punctual" }
```
Response `201`:
```json
{ "ratingId": 901, "stars": 5, "providerRatingAvg": 4.6 }
```
Errors: `409 BOOKING_NOT_COMPLETED`, `409 RATING_ALREADY_EXISTS`, `400 VALIDATION_ERROR`.

### 3.6 Report Module — `/api/reports` (AUTH)

#### `POST /api/reports`

Request:
```json
{
  "targetUserId": 88,
  "reason": "Provider did not show up and was rude on the phone"
}
```
Response `201`:
```json
{ "reportId": 701, "status": "OPEN", "message": "Report submitted. Admin will review." }
```
Errors: `400 VALIDATION_ERROR`, `404 USER_NOT_FOUND`, `400 CANNOT_REPORT_SELF`.

### 3.7 Chat Module — `/api/chat` (AUTH)

#### `POST /api/chat`

Request:
```json
{ "message": "How do I become a service provider?" }
```
Response `200`:
```json
{
  "reply": "To become a provider, register with the PROVIDER role, pick a service category (e.g. Electrician), and complete OTP email verification. After verification you can create service listings.",
  "domainRefused": false
}
```
For an out-of-domain query `domainRefused: true` with a fixed fallback reply. Errors: `503 AI_SERVICE_UNAVAILABLE` (Ollama down), `400 VALIDATION_ERROR`.

#### `GET /api/chat/history?limit=50&beforeId=`

Response `200` (chronological):
```json
{
  "items": [
    { "id": 901, "role": "USER", "content": "How do I book a plumber?", "domainRefused": false, "createdAt": "2026-08-20T12:00:00Z" },
    { "id": 902, "role": "BOT", "content": "Search the PLUMBER category, pick a listing within 3 km, and tap Book.", "domainRefused": false, "createdAt": "2026-08-20T12:00:01Z" }
  ]
}
```

### 3.8 Admin Module — `/api/admin` (all ADM)

#### `GET /api/admin/users?role=PROVIDER&status=ACTIVE&category=ELECTRICIAN&page=0&size=20`

Response `200` (paginated):
```json
{
  "items": [
    {
      "id": 42,
      "name": "Ramesh Kumar",
      "email": "ramesh@example.com",
      "role": "PROVIDER",
      "status": "ACTIVE",
      "category": "ELECTRICIAN",
      "createdAt": "2026-07-01T09:00:00Z",
      "jobCount": 34,
      "ratingAvg": 4.5,
      "reportsReceived": 2
    }
  ]
}
```
- Optional `category` filter applies to providers only (ignored for receivers); unknown category → `400 INVALID_CATEGORY`.
- Filters may be combined; each acts as an `AND` condition.

#### `GET /api/admin/users/{id}`

Response `200`: full detail incl. listings count, bookings, open reports. Errors: `404 USER_NOT_FOUND`.

#### `GET /api/admin/analytics/summary`

Response `200`:
```json
{
  "totalProviders": 128,
  "activeProviders": 114,
  "suspendedProviders": 12,
  "bannedProviders": 2,
  "totalReceivers": 420,
  "activeReceivers": 405,
  "totalListings": 310,
  "totalBookings": 956,
  "pendingBookings": 87,
  "acceptedBookings": 120,
  "rejectedBookings": 60,
  "cancelledBookings": 49,
  "completedBookings": 640,
  "avgRating": 4.3,
  "openReports": 7,
  "newUsersLast7Days": 45,
  "topCategories": [
    { "category": "ELECTRICIAN", "listings": 85 },
    { "category": "PLUMBER", "listings": 62 }
  ]
}
```

#### `GET /api/admin/analytics/bookings?from=2026-08-01&to=2026-08-20`

Response `200`: daily booking counts by status (trend for dashboard chart).

#### `GET /api/admin/reports?status=OPEN&page=0&size=20`

Response `200` (paginated):
```json
{
  "items": [
    {
      "id": 701,
      "reporterName": "Priya Sharma",
      "targetUserId": 88,
      "targetUserName": "Vikram Singh",
      "targetUserRole": "PROVIDER",
      "reason": "Provider did not show up and was rude on the phone",
      "status": "OPEN",
      "createdAt": "2026-08-19T18:00:00Z"
    }
  ]
}
```

#### `POST /api/admin/users/{id}/dismiss`

Request:
```json
{ "action": "SUSPEND", "reason": "Repeated no-shows confirmed by 2 reports" }
```
Response `200`:
```json
{ "userId": 88, "status": "SUSPENDED", "message": "User suspended; listings hidden and token revoked" }
```
Errors: `404 USER_NOT_FOUND`, `400 VALIDATION_ERROR` (action ∈ `SUSPEND`/`BAN`).

#### `POST /api/admin/users/{id}/reinstate`

Request:
```json
{ "reason": "Appeal accepted" }
```
Response `200`: `{ "userId": 88, "status": "ACTIVE", "message": "User reinstated" }`.

#### `POST /api/admin/reports/{id}/resolve`

Request:
```json
{ "action": "DISMISS_USER", "note": "Suspended provider for 30 days" }
```
Response `200`:
```json
{ "reportId": 701, "status": "DISMISSED", "message": "Report resolved" }
```
`action` ∈ `NO_ACTION` (mark RESOLVED) | `DISMISS_USER` (mark DISMISSED and suspend target).

### 3.9 Upload (covered by `POST /api/profile/photo`)

| Constraint | Value |
|---|---|
| Field name | `file` |
| Allowed MIME | `image/jpeg`, `image/png`, `image/webp` |
| Max size | 5 MB |
| Validation | MIME sniff (Apache Tika optional), `ImageIO`/dimension decode sanity, filename sanitized |
| Storage path | `{uploads.dir}/{ROLE}/{userId}/photo.{ext}` (old file deleted on overwrite) |
| DB | `users.photo_path` = `/uploads/{ROLE}/{userId}/photo.ext` |

---

## 4. Sequence Diagrams

### 4.1 Registration + OTP Email Verification

```mermaid
sequenceDiagram
    participant U as Flutter App
    participant A as AuthController
    participant S as AuthService
    participant O as OtpService
    participant M as MailService
    participant P as Mailpit (SMTP)
    participant D as PostgreSQL

    U->>A: POST /api/auth/register (name,email,pwd,role,category?,lat,lng?)
    A->>S: register(dto)
    S->>D: create User (role, status=PENDING, bcrypt hash)
    S->>D: create ServiceProvider/ServiceReceiver row (1:1)
    S->>O: issueOtp(email, "REGISTER")
    O->>O: SecureRandom 6-digit code; store SHA-256 hash + 10-min expiry
    O->>M: sendOtpEmail(email, code)
    M->>P: SMTP message
    P-->>M: accepted
    S-->>A: 201 {userId, message:"OTP sent"}
    A-->>U: 201
    U->>A: POST /api/auth/verify-otp (email, otp, purpose=REGISTER)
    A->>O: verify(email, otp, REGISTER)
    O->>D: fetch latest UNUSED, unexpired record
    O->>O: compare SHA-256; check expiry & attempts
    alt valid
        O->>D: mark VERIFIED; AuthService sets user ACTIVE
        S-->>U: 200 {message:"Account activated"}
    else invalid/expired/max attempts
        O-->>U: 400 OTP_INVALID | OTP_EXPIRED | OTP_TOO_MANY_ATTEMPTS
    end
```

### 4.2 Login + JWT Issuance

```mermaid
sequenceDiagram
    participant U as Flutter App
    participant A as AuthController
    participant S as AuthService
    participant J as JwtService
    participant D as PostgreSQL

    U->>A: POST /api/auth/login (email, password)
    A->>S: login(dto)
    S->>D: load User by email
    alt no user or bcrypt mismatch
        S-->>U: 401 INVALID_CREDENTIALS
    else user.status != ACTIVE
        S-->>U: 403 EMAIL_NOT_VERIFIED | ACCOUNT_DISMISSED
    else ok
        J->>J: build JWT (sub=userId, role, email, iat, exp=+30min), HS256
        S-->>U: 200 {token, expiresInSeconds:1800, user profile}
        U->>U: persist token in flutter_secure_storage
    end
    Note over U,J: Every subsequent request:<br/>Authorization: Bearer <token><br/>JwtAuthenticationFilter validates signature/expiry,<br/>re-loads user, rejects if status != ACTIVE (dismissal revocation)
```

### 4.3 Forgot Password + OTP Reset

```mermaid
sequenceDiagram
    participant U as Flutter App
    participant A as AuthController
    participant O as OtpService
    participant M as MailService
    participant P as Mailpit
    participant D as PostgreSQL

    U->>A: POST /api/auth/forgot-password (email)
    A->>O: issueOtp(email, "PASSWORD_RESET") (rate-limit: 1/min, always 200)
    O->>D: store hashed OTP, 10-min expiry, invalidate previous UNUSED
    O->>M: sendOtpEmail(email, code)
    M->>P: SMTP
    O-->>U: 200 {message:"OTP sent"}
    U->>A: POST /api/auth/reset-password (email, otp, newPassword)
    A->>O: verify(email, otp, PASSWORD_RESET)
    alt valid
        O->>S: AuthService.resetPassword(email, newPassword)
        S->>D: UPDATE users SET password_hash = bcrypt(new) ; OTP marked CONSUMED
        S-->>U: 200 {message:"Password reset successful"}
    else invalid
        O-->>U: 400 OTP_INVALID/EXPIRED/TOO_MANY_ATTEMPTS
    end
```

### 4.4 Service Booking: Request → Accept/Reject → Status

```mermaid
sequenceDiagram
    participant R as Receiver (Flutter)
    participant RC as ReceiverController
    participant LS as LocationService
    participant BS as BookingService
    participant M as MailService
    participant D as PostgreSQL
    participant P as Provider (Flutter)
    participant PC as ProviderController

    R->>RC: POST /api/receiver/bookings (listingId, lat, lng, address, desc)
    RC->>BS: createBooking(dto)
    BS->>D: load listing + provider (coordinates)
    BS->>LS: withinRadius(providerLat, providerLng, receiverLat, receiverLng, 3.0)
    alt > 3 km
        BS-->>R: 422 PROVIDER_OUT_OF_RADIUS
    else within
        BS->>D: INSERT booking (status=PENDING)
        BS->>M: notify provider by email (new request)
        BS-->>R: 201 {id, status:PENDING}
        R-->>P: (email + in-app refresh)
        P->>PC: GET /api/provider/bookings?status=PENDING
        P->>PC: POST /api/provider/bookings/{id}/accept | reject {reason}
        PC->>BS: respond(bookingId, ACCEPT|REJECT, reason)
        BS->>D: status=ACCEPTED/REJECTED, responded_at, reject_reason
        BS->>M: notify receiver by email
        BS-->>P: 200 {status}
        P->>PC: POST /api/provider/bookings/{id}/complete
        PC->>BS: complete(bookingId) [requires ACCEPTED]
        BS->>D: status=COMPLETED, completed_at
        BS->>D: provider.job_count++, receiver.services_received_count++
        BS-->>P: 200 {status:COMPLETED}
        BS->>M: notify receiver "job complete - rate now"
    end
```

### 4.5 Rating Submission After Completion

```mermaid
sequenceDiagram
    participant R as Receiver (Flutter)
    participant C as RatingController
    participant S as RatingService
    participant D as PostgreSQL

    R->>C: POST /api/receiver/bookings/{id}/rating {stars, comment}
    C->>S: rate(bookingId, receiverId, dto)
    S->>D: load booking
    alt booking.status != COMPLETED
        S-->>R: 409 BOOKING_NOT_COMPLETED
    else rating already exists (unique booking_id)
        S-->>R: 409 RATING_ALREADY_EXISTS
    else valid
        S->>D: INSERT rating (stars 1..5, comment)
        S->>D: recompute provider rating_avg/rating_count
        S-->>R: 201 {ratingId, providerRatingAvg}
    end
```

### 4.6 Chatbot Query with Domain Restriction

```mermaid
sequenceDiagram
    participant U as Flutter (Chatbot UI)
    participant C as ChatController
    participant CS as ChatbotService
    participant G as DomainGuard
    participant SS as ChatSessionService
    participant AI as Spring AI ChatClient
    participant O as Ollama (Qwen3:4b)
    participant D as PostgreSQL

    U->>C: POST /api/chat {message}
    C->>CS: ask(message, userId)
    CS->>SS: getOrCreateSession(userId)
    SS->>D: chat_sessions (lazy)
    CS->>G: guard(message)
    alt clearly out-of-domain (keyword/whitelist classifier)
        G-->>CS: REFUSED
        CS->>SS: persist USER msg + BOT fallback (domain_refused=true)
        CS-->>U: 200 {reply: <fallback>, domainRefused: true}
    else in-domain
        CS->>AI: prompt(system=domain-constrained, user=message)
        AI->>O: HTTP POST localhost:11434 (qwen3:4b)
        O-->>AI: completion text
        AI-->>CS: reply
        CS->>SS: persist USER msg + BOT reply (domain_refused=false)
        CS-->>U: 200 {reply, domainRefused: false}
    end
    alt Ollama unreachable
        CS-->>U: 503 AI_SERVICE_UNAVAILABLE
    end
```

### 4.7 Admin Report Review + User Dismissal

```mermaid
sequenceDiagram
    participant T as Reporter (Flutter)
    participant A as Admin (Flutter)
    participant AC as AdminController
    participant AS as AdminService
    participant D as PostgreSQL

    T->>AC: POST /api/reports {targetUserId, reason}
    AC->>AS: submitReport(dto)
    AS->>D: INSERT report (status=OPEN)
    AS-->>T: 201 {reportId}
    A->>AC: GET /api/admin/reports?status=OPEN
    A->>AC: GET /api/admin/users/{id} (verify evidence)
    A->>AC: POST /api/admin/users/{id}/dismiss {action, reason}
    AC->>AS: dismissUser(userId, action, reason)
    AS->>D: users.status = SUSPENDED|BANNED
    AS->>D: deactivate provider listings (is_active=false) if provider
    AS->>D: resolve related OPEN reports
    AS-->>A: 200 {status:SUSPENDED, message}
    Note over A,D: Existing JWTs rejected next request because<br/>JwtAuthenticationFilter re-checks users.status
```

---

## 5. Class-Level Design

### 5.1 JPA Entity Classes (representative)

> All entities extend a shared `BaseEntity` with `createdAt`/`updatedAt` (`@PrePersist`/`@PreUpdate`).

```java
@Entity @Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = IDENTITY) Long id;
    @Column(nullable = false) String name;
    @Column(nullable = false, unique = true) String email;
    @Column(name = "password_hash", nullable = false) String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false) Role role;   // PROVIDER, RECEIVER, ADMIN
    @Enumerated(EnumType.STRING) @Column(nullable = false)
        UserStatus status = UserStatus.PENDING;                          // PENDING, ACTIVE, SUSPENDED, BANNED
    @Column(name = "photo_path") String photoPath;
    String bio;

    @OneToOne(mappedBy = "user", cascade = ALL, fetch = LAZY)
    ServiceProvider providerProfile;
    @OneToOne(mappedBy = "user", cascade = ALL, fetch = LAZY)
    ServiceReceiver receiverProfile;
}
```

```java
@Entity @Table(name = "service_providers")
public class ServiceProvider {
    @Id @GeneratedValue(strategy = IDENTITY) Long id;
    @OneToOne(fetch = LAZY) @JoinColumn(name = "user_id", nullable = false, unique = true)
    User user;
    @Column(nullable = false) String category;                       // FK to ServiceCategory.code (enum-backed)
    @Column(nullable = false) double latitude;
    @Column(nullable = false) double longitude;
    String address;
    @Column(name = "service_radius_km", nullable = false) BigDecimal serviceRadiusKm = new BigDecimal("3.00");
    @Column(name = "rating_avg") BigDecimal ratingAvg = BigDecimal.ZERO;
    @Column(name = "rating_count") Integer ratingCount = 0;
    @Column(name = "job_count") Integer jobCount = 0;

    @OneToMany(mappedBy = "provider", cascade = ALL)
    List<ServiceListing> listings;
    @OneToMany(mappedBy = "provider")
    List<Booking> bookings;
}
```

```java
@Entity @Table(name = "bookings")
public class Booking {
    @Id @GeneratedValue(strategy = IDENTITY) Long id;
    @ManyToOne(fetch = LAZY) @JoinColumn(name = "receiver_id", nullable = false) ServiceReceiver receiver;
    @ManyToOne(fetch = LAZY) @JoinColumn(name = "provider_id", nullable = false) ServiceProvider provider;
    @ManyToOne(fetch = LAZY) @JoinColumn(name = "listing_id", nullable = false) ServiceListing listing;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    BookingStatus status = BookingStatus.PENDING;   // PENDING, ACCEPTED, REJECTED, CANCELLED, COMPLETED
    @Column(nullable = false) String address;
    @Column(nullable = false, columnDefinition = "text") String description;
    @Column(nullable = false) double latitude;
    @Column(nullable = false) double longitude;
    @Column(name = "reject_reason") String rejectReason;

    @OneToOne(mappedBy = "booking") Rating rating;
}
```

Remaining entities (`ServiceListing`, `Rating`, `Report`, `OtpVerification`, `ChatSession`, `ChatMessage`, `ServiceReceiver`, `ServiceCategory`) follow the same pattern with the relationships shown in §2.6.

**Relationship rules:** `User → ServiceProvider/ServiceReceiver` are `@OneToOne`; `ServiceProvider → ServiceListing → Booking` are `@OneToMany`/`@ManyToOne`; `Booking → Rating` is `@OneToOne` (mirrors UNIQUE booking_id); `ChatSession → ChatMessage` is `@OneToMany`. All collections `fetch = LAZY`; explicit `JOIN FETCH`/`@EntityGraph` used in repository queries that need children.

### 5.2 Service-Layer Responsibilities

| Class | Key methods (signature-level intent) |
|---|---|
| **AuthService** | `register(RegisterRequest) → Long` (validates email uniqueness, role, category, hashes password, creates 1:1 profile, triggers OTP); `verifyRegistration(email, otp)`; `login(LoginRequest) → LoginResponse` (bcrypt + status checks, issues JWT); `resetPassword(email, otp, newPassword)`; `logout()` (client-side token discard only). |
| **ListingService** | `create(provider, dto) → Listing` (rejects category that differs from the provider's registered category with `CATEGORY_MISMATCH`); `update(provider, id, dto)`; `deactivate(provider, id)` (soft-delete via `is_active=false`; blocked while referenced by bookings); `listByProvider(provider, page)`. |
| **OtpService** | `issue(email, purpose)` (SecureRandom 6-digit; 60 s resend cooldown; store SHA-256, 10-min TTL; invalidate previous UNUSED); `verify(email, otp, purpose)` (hash-compare, expiry check, increment `attempt_count`, invalidate after 5 attempts); `markConsumed(id)`. |
| **BookingService** | `create(receiver, dto) → Booking` (loads listing/provider, calls LocationService, enforces 3 KM, INSERT PENDING, notify provider); `respond(provider, id, accept, reason)` (validates ownership + PENDING state); `complete(provider, id)` (requires ACCEPTED; increments `job_count` + `services_received_count`; notify receiver); `cancel(receiver, id)` (only while PENDING). |
| **RatingService** | `rate(receiver, bookingId, dto) → Rating` (validates COMPLETED + not-yet-rated via UNIQUE constraint, recomputes provider `rating_avg`/`rating_count` in same transaction). |
| **LocationService** | `distanceKm(lat1, lng1, lat2, lng2) → double` (Haversine, earth radius 6371); `withinRadius(provider, receiverLat, receiverLng, radiusKm) → boolean`; `searchNearby(category, lat, lng, radiusKm) → List<SearchResultDto>` (native query from §2.4). |
| **ChatbotService** | `ask(userId, message) → ChatResponse` (session lookup, DomainGuard check, Spring AI call or fallback, persist messages, catch Ollama failures → `AI_SERVICE_UNAVAILABLE`). |
| **AdminService** | `listUsers(role, status, category, page)` (category applies to providers only; throws `INVALID_CATEGORY` for unknown codes); `getUserDetail(id)`; `analyticsSummary()`; `listReports(status, page)`; `resolveReport(id, action, note)`; `dismissUser(id, action, reason)` (set status, deactivate listings, resolve reports); `reinstate(id)`. |
| **FileStorageService** | `storeProfilePhoto(user, MultipartFile) → String` (ImageValidator then write to `{uploads}/{ROLE}/{userId}/photo.{ext}`, delete old, return relative path); `deleteOld(path)`; `loadAsResource(relativePath)`. |

### 5.3 DTO vs Entity Separation

- **DTOs** are the only objects crossing the HTTP boundary (`controller → dto`); **entities never serialized**.
- **Mapping:** MapStruct mappers per module (`UserMapper`, `AdminMapper`, etc.) generated at build time, `componentModel = "spring"`. Manual `toDto(...)` methods are acceptable for small mappers (e.g. `ListingResponse`).
- **Naming:** request DTOs `...Request`, responses `...Response`/`...Dto`. Requests carry `jakarta.validation` annotations (§9.3).
- **Sensitive fields** (`password_hash`, `otp_hash`, internal flags) are never present on DTOs.

---

## 6. Security Design (Low-Level)

### 6.1 Authentication Mechanism — JWT

**Decision (per HLD §9.3):** stateless **JWT bearer** auth.

- **Algorithm:** HS256, secret from `app.jwt.secret` (env-provided, ≥ 64 bytes in dev; placeholder in §10).
- **Claims:** `sub` (userId), `role` (PROVIDER/RECEIVER/ADMIN), `email`, `iat`, `exp` (30 minutes). Optional `jti` for future revocation lists.
- **Filter flow (`JwtAuthenticationFilter`):** read `Authorization: Bearer <t>` → validate signature + expiry → load user from DB by `sub` → **reject if `status != ACTIVE`** (this is the dismissal/revocation mechanism per HLD §6.6 — no server-side session store needed) → build `UsernamePasswordAuthenticationToken` with `ROLE_<role>` authority → set SecurityContext.
- **Login throttling:** simple in-memory attempt limiter (e.g. 5 failures → 15 min lock) to keep local scope honest; no distributed store needed.

### 6.2 Password Hashing

- Spring Security `BCryptPasswordEncoder` (strength 10). Never stored plaintext; `users.password_hash`.

### 6.3 OTP Rules

| Rule | Value |
|---|---|
| Length | 6 numeric digits (SecureRandom) |
| Storage | SHA-256 hex of code (per-request salt optional) |
| TTL | 10 minutes (`expires_at`) |
| Single-use | status `UNUSED → VERIFIED/CONSUMED` |
| Attempts | max 5 `attempt_count`, then invalidate → `OTP_TOO_MANY_ATTEMPTS` |
| Resend cooldown | 60 s (checked against latest `created_at` for same email+purpose) |
| Scope | one purpose per record (`REGISTER` / `PASSWORD_RESET`), prior UNUSED codes invalidated |

### 6.4 Role-Based Endpoint Protection

- `SecurityFilterChain` bean: permit all on `/api/auth/register`, `/api/auth/verify-otp`, `/api/auth/login`, `/api/auth/forgot-password`, `/api/auth/reset-password`, and `/uploads/**` (public photo reads); require authentication on everything else.
- Method-level `@PreAuthorize` (`@EnableMethodSecurity`) enforces module roles:
  - `PROVIDER`: `/api/provider/**`
  - `RECEIVER`: `/api/receiver/**`
  - `ADMIN`: `/api/admin/**`
  - `AUTH`: `/api/profile/**`, `/api/chat/**`, `/api/reports`
- Ownership enforced in services (e.g. provider can only act on own listings/bookings) → `403 NOT_OWNER`.
- CORS: local dev allows the emulator/device origins on `http://<LAN-IP>:8080` and `http://10.0.2.2:8080` (mobile doesn't enforce CORS, but enables future web testing).

### 6.5 File Upload Validation Rules (Profile Photos)

| Check | Rule |
|---|---|
| Extension | `.jpg`, `.jpeg`, `.png`, `.webp` |
| MIME | `image/jpeg`, `image/png`, `image/webp` (sniffed from content, not client header) |
| Size | ≤ 5 MB (`spring.servlet.multipart.max-file-size`) |
| Decode | `ImageIO`/image decoder must succeed (rejects renamed/ corrupt files) |
| Path | server-generated: `{ROLE}/{userId}/photo.{ext}` — never client-supplied names |
| Storage | outside web root at `{uploads.dir}`, served only via static handler mapping |

---

## 7. Flutter (Mobile) App Low-Level Design

### 7.1 State Management — Riverpod

**Decision:** **Riverpod** (with `flutter_riverpod`).

**Justification:** compile-safe providers with no `BuildContext` dependency (pure-Dart service/repository providers are trivially testable), first-class `AsyncValue` handling for every network call, simple `ref.watch/ref.read` on screens, and it fits a feature-folder structure cleanly. `Provider` is too manual (no codegen, context-bound); `Bloc` adds boilerplate that is overkill for this app's screen-per-feature mapping.

### 7.2 Folder / Module Structure

```
lib/
├── main.dart
├── app.dart                     # MaterialApp, routes, theme (Material 3), auth gate
├── core/
│   ├── config/
│   │   ├── app_config.dart      # reads --dart-define base URL (§10.3)
│   │   └── constants.dart
│   ├── theme/app_theme.dart
│   ├── network/
│   │   ├── api_client.dart      # Dio instance + JWT interceptor
│   │   ├── api_exception.dart
│   │   └── error_mapper.dart    # maps ErrorResponse -> user messages
│   ├── storage/
│   │   ├── token_store.dart     # flutter_secure_storage wrapper
│   │   └── session_provider.dart
│   ├── models/                  # shared enums: UserRole, BookingStatus,
│   │                            #   ServiceCategoryCode, PriceUnit
│   ├── utils/validators.dart    # email/password/otp validators
│   └── widgets/                 # shared: LoadingView, ErrorView, EmptyView,
│                                #   StarRating, CategoryIcon, AppTextField
├── features/
│   ├── auth/   (screens + providers: welcome, login, signup, otp_verify,
│   │            forgot_password, reset_password)
│   ├── home/   (shell w/ role-aware bottom nav or drawer + home screen)
│   ├── profile/ (view/edit profile, photo upload)
│   ├── provider/ (listings list/create/edit, booking requests, provider stats)
│   ├── receiver/ (search, booking create, my bookings, booking detail)
│   ├── rating/  (rating sheet)
│   ├── chatbot/ (chat screen)
│   ├── admin/   (dashboard, user list, reports queue, user detail)
│   └── about/   (about_us, contact_us)
└── assets/icons/categories/     # ic_electrician.png, ic_plumber.png, ... (bundled)
```

Each feature contains `data/repository.dart`, `domain/provider.dart` (Riverpod), `presentation/` screens + widgets. Shared domain models live in `core/models`.

### 7.3 Screen List → Feature Mapping

| Screen | Route | Feature | Auth |
|---|---|---|---|
| Welcome | `/welcome` | auth | public |
| Login | `/login` | auth | public |
| Signup (role + category dropdown) | `/signup` | auth | public |
| OTP Verification | `/otp-verify` | auth | public |
| Forgot Password | `/forgot-password` | auth | public |
| Reset Password | `/reset-password` | auth | public |
| Home / Shell (bottom nav or drawer, role-aware) | `/home` | home | AUTH |
| Search (category + radius, map/list) | `/search` | receiver | REC |
| Booking Create (GPS + address + description) | `/booking-create` | receiver | REC |
| My Bookings / Booking Status | `/bookings` , `/bookings/{id}` | receiver | REC |
| Rating (post-completion) | `/rating/{bookingId}` | rating | REC |
| Provider Profile (own) | `/provider-profile` | provider | PRO |
| Listing Create / Edit / List | `/listings`, `/listing-form` | provider | PRO |
| Booking Requests (accept/reject/complete) | `/provider-bookings` | provider | PRO |
| Chatbot | `/chat` | chatbot | AUTH |
| Admin Dashboard | `/admin` | admin | ADM |
| Users / Reports Queue | `/admin/users`, `/admin/reports` | admin | ADM |
| About Us / Contact Us | `/about`, `/contact` | about | public |

Navigation shell: **bottom navigation bar** for Receiver/Provider tabs (Home, Search/Requests, Chat, Profile), **drawer** for Admin (Dashboard, Users, Reports) — per HLD §4.1.

### 7.4 API Service Layer

- **HTTP client:** `Dio` with two interceptors:
  1. `AuthInterceptor` — attaches `Authorization: Bearer <token>` from `TokenStore`; on `401`, clears token and routes to login.
  2. `LogInterceptor` (dev only).
- **Base URL** from `AppConfig.apiBaseUrl` (dart-define, §10.3).
- **Model layer:** `json_serializable` DTOs mirroring backend responses; `freezed` for sealed result/state types in providers.
- **Providers:** every call is a Riverpod `FutureProvider`/`AsyncNotifier` consuming feature repositories; UI renders via `AsyncValue.when(loading/data/error)` with retry.
- **Upload:** `MultipartFile` via `Dio` `FormData` (`file` field), progress callback on profile photo screen.

### 7.5 Local Icon Asset Mapping Strategy

Backend returns **category codes only** (`ELECTRICIAN`, `PLUMBER`, ...). Flutter maps code → bundled asset via a static map (per HLD §2.1 "icons resolved client-side from assets, not uploaded"):

```dart
enum ServiceCategoryCode { electrician, mechanic, plumber, lpgGas, maid, grooming, unknown }

const categoryAssetMap = <String, String>{
  'ELECTRICIAN': 'assets/icons/categories/ic_electrician.png',
  'MECHANIC':    'assets/icons/categories/ic_mechanic.png',
  'PLUMBER':     'assets/icons/categories/ic_plumber.png',
  'LPG_GAS':     'assets/icons/categories/ic_lpg_gas.png',
  'MAID':        'assets/icons/categories/ic_maid.png',
  'GROOMING':    'assets/icons/categories/ic_grooming.png',
};

String assetFor(String code) => categoryAssetMap[code] ?? 'assets/icons/categories/ic_placeholder.png';
String displayName(String code) => ...;  // localizable label map
```

- The map is duplicated intentionally on the client (server never sends image URLs/bytes for categories).
- Unknown/unmapped codes fall back to a placeholder icon.
- `CategoryIcon` widget (in `core/widgets`) resolves code → asset and is reused across Search, Listing, Admin, and Signup screens.

### 7.6 Location & Permissions Handling

- **Plugin:** `geolocator` for GPS (permission request, `requestPermission()` with rationale; accuracy threshold `LocationAccuracy.high`).
- **Accuracy check:** before booking, if `location.accuracy > 100 m` (HLD §9.5), show a prompt to retry — bookings are submitted with the coordinates anyway, but the backend enforces 3 KM.
- **Map plugin (default):** `flutter_map` (Leaflet/OSM tiles) — no API key required, consistent with HLD §8 decision.
  - Search screen shows a `FlutterMap` with the receiver's pin and provider pins within radius.
  - Optional upgrade: swap `flutter_map` for `google_maps_flutter` behind a `MapView` abstraction (feature flag `USE_GOOGLE_MAPS` + key in `--dart-define`) — satisfies HLD §8 "Google Maps as optional key-based upgrade".
- **Android manifest permissions:** `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `INTERNET`, `CAMERA` (image_picker).

### 7.7 Image Picker / Upload Flow (Profile Photo)

1. Tap avatar → bottom sheet: *Camera* | *Gallery* (uses `image_picker`, requesting runtime permissions at point of use per HLD §9.3).
2. Cropping/resizing optional (e.g. `image_picker` maxWidth/maxHeight 1024) to stay under the 5 MB limit.
3. `POST /api/profile/photo` as `multipart/form-data` via Dio with progress indicator.
4. On `200`, update local user state with returned `photoPath`; server URL = `AppConfig.apiBaseUrl + photoPath`.
5. `400 INVALID_FILE_TYPE / FILE_TOO_LARGE` → surfaced via `ErrorMapper` as friendly messages.

---

## 8. Chatbot Domain-Restriction Design (Spring AI + Ollama Qwen3:4b)

Per HLD §4.3: domain guard + template-based retrieval (no vector store in v1).

### 8.1 System Prompt Design

- A constant `SYSTEM_PROMPT` (StringTemplate-based) that:
  - Defines the bot's persona: *"Smart Local Service assistant. You only answer questions about this app: account, registration, OTP, login, password reset, service categories (Electrician, Mechanic, Plumber, LPG Gas, Maid, Grooming), listings, bookings, the 3 km radius, ratings, reports, pricing units, and how to use the app."*
  - Explicitly instructs refusal behavior: *"If the question is outside these topics (weather, politics, general knowledge, code, personal advice), reply exactly: <FALLBACK>. Do not answer it."*
  - Injects static FAQ facts (how to become a provider, how to book, radius rule, how to rate, contact info).
- Prompt template (Spring AI `PromptTemplate` / `SystemMessage + UserMessage`):
```
System: {systemPrompt}
History: {recentHistory}   // last N=6 messages from chat_messages
User: {userMessage}
```

### 8.2 Domain Guard (pre-LLM classifier)

Two-stage check in `DomainGuard.guard(message) → GUARD_RESULT {ALLOWED, REFUSED}`:

1. **Off-domain keyword heuristic:** blacklist signal terms (weather, politics, sports, finance, coding, recipes, "write an essay", etc.). High-confidence match → `REFUSED` immediately (no LLM call).
2. **Allowed-topic whitelist:** category names, and app-domain terms (book, booking, OTP, password, register, login, listing, price, radius, km, rating, rate, provider, receiver, admin, report, contact, FAQ, category names). A message containing at least one strong whitelist term (or no blacklist terms) → `ALLOWED` (LLM decides with constrained prompt).

This layered approach keeps obvious junk from ever hitting the local LLM (saving CPU, HLD §9.4) while still letting Qwen3 handle phrasing variation.

### 8.3 Fallback Response Design

- Fixed, friendly fallback string (single constant, used by both guard and prompt-instructed refusal):
> *"I'm the Smart Local Service assistant and I can only help with questions about this app — like accounts, OTP login, service categories, bookings, the 3 km radius, ratings, and reports. Please ask me something related to that!"*

- Always returned with `domainRefused: true` so the Flutter UI can style it distinctly (per HLD §4.1).

### 8.4 Request/Response Flow

1. `ChatController` → `ChatbotService.ask(userId, message)`.
2. `ChatSessionService.getOrCreateSession(userId)` (lazy one-per-user in v1; new session on 24 h inactivity).
3. `DomainGuard` check → refuse or proceed.
4. Proceed: build prompt (system + last 6 messages history) → `ChatClient.call(Prompt)` (Spring AI `OllamaChatModel`, model `qwen3:4b`, host `http://localhost:11434`).
5. Extract `content` from `ChatResponse`, persist `chat_messages` (USER + BOT rows), update `last_activity_at`.
6. `OllamaApiException`/connect failure → `503 AI_SERVICE_UNAVAILABLE` (Flutter shows "AI service offline" state, not a crash).

### 8.5 Chat History Persistence

- `chat_sessions` (one per user, lazy) + `chat_messages` rows (`USER`, `BOT`, optional `SYSTEM`).
- `GET /api/chat/history` streams last N messages for the app to render on opening the chat screen.
- `domain_refused` flag stored per BOT message for analytics (refusal rate) and UI styling.

---

## 9. Error Handling & Validation Strategy

### 9.1 Global Exception Handling

- `@RestControllerAdvice GlobalExceptionHandler` with `@ExceptionHandler` methods mapping every exception to `ApiError`:

```json
{
  "code": "PROVIDER_OUT_OF_RADIUS",
  "message": "This provider is outside your 3 km service radius",
  "timestamp": "2026-08-20T10:00:00Z",
  "path": "/api/receiver/bookings"
}
```

| Exception | HTTP | ErrorCode |
|---|---|---|
| `BusinessException` (domain) | 400/403/404/409/422 (set per instance) | business-specific (see table below) |
| `MethodArgumentNotValidException` | 400 | `VALIDATION_ERROR` |
| `MissingServletRequestParameterException` | 400 | `VALIDATION_ERROR` |
| `MethodArgumentTypeMismatchException` | 400 | `VALIDATION_ERROR` |
| `ConstraintViolationException` | 400 | `VALIDATION_ERROR` |
| `AccessDeniedException` | 403 | `ACCESS_DENIED` |
| `BadCredentialsException` | 401 | `INVALID_CREDENTIALS` |
| `MaxUploadSizeExceededException` | 400 | `FILE_TOO_LARGE` |
| `NoResourceFoundException` | 404 | `RESOURCE_NOT_FOUND` |
| `Exception` (fallback) | 500 | `INTERNAL_ERROR` |

### 9.2 Error Codes (domain)

| Code | Meaning |
|---|---|
| `EMAIL_ALREADY_REGISTERED` | register duplicate |
| `INVALID_CATEGORY` | unknown service category |
| `CATEGORY_MISMATCH` | listing category ≠ provider's registered category |
| `OTP_INVALID` / `OTP_EXPIRED` / `OTP_TOO_MANY_ATTEMPTS` / `OTP_RESEND_COOLDOWN` | OTP failures |
| `USER_NOT_FOUND` | lookup miss |
| `EMAIL_NOT_VERIFIED` | login before OTP verify |
| `ACCOUNT_DISMISSED` | suspended/banned login or token use |
| `INVALID_CREDENTIALS` | login bad email/password |
| `LISTING_NOT_FOUND` / `PROVIDER_NOT_FOUND` | search/booking targets |
| `PROVIDER_OUT_OF_RADIUS` | 422 on booking/search beyond 3 km |
| `INVALID_BOOKING_STATE` | 409 illegal transition |
| `BOOKING_NOT_COMPLETED` / `RATING_ALREADY_EXISTS` | rating guard failures |
| `NOT_OWNER` / `ACCESS_DENIED` | ownership/role violations |
| `INVALID_FILE_TYPE` / `FILE_TOO_LARGE` / `FILE_CORRUPT` | upload failures |
| `CANNOT_REPORT_SELF` | report self-target |
| `AI_SERVICE_UNAVAILABLE` | Ollama unreachable (503) |

### 9.3 Validation

- `spring-boot-starter-validation`; `jakarta.validation` annotations on all request DTOs:
  - `name`: `@NotBlank @Size(max=100)`
  - `email`: `@NotBlank @Email @Size(max=255)`
  - `password`: `@NotBlank @Size(min=8, max=64)` (+ pattern check for letters+digits)
  - `otp`: `@NotBlank @Pattern(regexp="\\d{6}")`
  - `role`: `@NotNull`, must be PROVIDER/RECEIVER
  - `category` (provider only): `@NotBlank` + exists in service_categories + **must equal the provider's own registered category** (checked in `ListingService`, throws `CATEGORY_MISMATCH`)
  - `title`: `@NotBlank @Size(max=120)`; `description`: `@NotBlank @Size(max=2000)`
  - `price`: `@NotNull @DecimalMin("0.0") @Digits(integer=8, fraction=2)`
  - `stars`: `@NotNull @Min(1) @Max(5)`
  - `latitude`/`longitude`: `@NotNull` + `@DecimalMin/@DecimalMax` range checks
  - `newPassword`: same policy as password (min 8, letters+digits)
- `@Valid` on controller params; field errors aggregated into `VALIDATION_ERROR` with the first message (mobile shows one friendly message).
- **Login/forgot-password note:** `forgot-password` always returns `200` for a non-existent email (anti-enumeration); login returns generic `401 INVALID_CREDENTIALS`.

---

## 10. Local Deployment / Run Configuration (Low-Level)

### 10.1 docker-compose.yml Structure

Services: **postgres**, **mailpit**, **ollama**, **backend**. Ollama image variant (`ollama/ollama`) runs the Qwen3:4b model; a healthcheck + `entrypoint` pulls the model on first boot.

```yaml
services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: smart_service
      POSTGRES_USER: smart_user
      POSTGRES_PASSWORD: ${DB_PASSWORD}      # dev placeholder
    ports: ["5432:5432"]
    volumes: [pgdata:/var/lib/postgresql/data]
    healthcheck: { test: ["CMD-SHELL", "pg_isready -U smart_user"], interval: 5s }

  mailpit:
    image: axllent/mailpit
    ports: ["8025:8025", "1025:1025"]          # 8025 UI, 1025 SMTP

  ollama:
    image: ollama/ollama
    ports: ["11434:11434"]
    volumes: [ollama:/root/.ollama]
    entrypoint: ["/bin/sh", "-c"]
    command: >
      "ollama serve & sleep 5 && ollama pull qwen3:4b && wait"

  backend:
    build: ./backend
    ports: ["8080:8080"]
    depends_on: [postgres, mailpit, ollama]
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/smart_service
      SPRING_DATASOURCE_USERNAME: smart_user
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD}
      SPRING_MAIL_HOST: mailpit
      SPRING_MAIL_PORT: 1025
      SPRING_AI_OPENAI_BASE_URL: ""                # not used
      OLLAMA_BASE_URL: http://ollama:11434
      APP_UPLOADS_DIR: /app/uploads
      APP_JWT_SECRET: ${JWT_SECRET}
    volumes: [uploads:/app/uploads]

volumes: { pgdata: {}, ollama: {}, uploads: {} }
```

> When the backend runs on the host (faster for debugging) instead of the container, DB/Ollama/Mailpit are reached at `localhost` (see 10.2).

### 10.2 application.yml Key Configuration

```yaml
server:
  port: 8080
  servlet.context-path: /api          # base path from §3.1

spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL:jdbc:postgresql://localhost:5432/smart_service}
    username: ${SPRING_DATASOURCE_USERNAME:smart_user}
    password: ${SPRING_DATASOURCE_PASSWORD:dev_password}
  jpa:
    hibernate.ddl-auto: validate      # schema applied via Flyway/SQL scripts
    properties.hibernate.format_sql: true
  servlet.multipart:
    max-file-size: 5MB
    max-request-size: 6MB
  mail:
    host: ${SPRING_MAIL_HOST:localhost}
    port: ${SPRING_MAIL_PORT:1025}
    properties.mail.smtp.auth: false   # Mailpit needs none
  ai:
    ollama:
      base-url: ${OLLAMA_BASE_URL:http://localhost:11434}
      chat.options.model: qwen3:4b
      chat.options.temperature: 0.3

app:
  jwt:
    secret: ${APP_JWT_SECRET:change-me-64-char-min-dev-secret}
    expiration-minutes: 30
  uploads:
    dir: ${APP_UPLOADS_DIR:./uploads}
  admin:
    seed-email: ${ADMIN_SEED_EMAIL:admin@smartlocal.app}
    seed-password: ${ADMIN_SEED_PASSWORD:AdminPass123!}

# Serve /uploads/** from the filesystem so the app can fetch photoPath
spring.web.resources.static-locations:
  - file:${APP_UPLOADS_DIR:./uploads}/
  - classpath:/static/
```
*(or a `WebMvcConfigurer.addResourceHandlers` mapping `/uploads/** → file:${app.uploads.dir}/` for explicit control.)*

- **Schema management:** Flyway migrations (`V1__init.sql`) applying the schema of §2, or `ddl-auto: update` for final-year speed. Flyway recommended for the demo.
- **SMTP:** Mailpit on host `localhost:1025`, UI at `http://localhost:8025` to read OTP emails (HLD §4.5).
- **Ollama:** `http://localhost:11434` (or `http://ollama:11434` inside compose network).

### 10.3 Flutter App Backend Connectivity

- **Base URL via `--dart-define`** in `app_config.dart`:

```
# Emulator
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/api

# Physical device on same Wi-Fi
flutter run --dart-define=API_BASE_URL=http://192.168.x.x:8080/api

# Optional Google Maps upgrade
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/api --dart-define=USE_GOOGLE_MAPS=true --dart-define=GOOGLE_MAPS_KEY=<key>
```

- Backend must bind `0.0.0.0` (Spring Boot default) and Windows firewall must allow inbound TCP 8080 (per HLD §10.2).
- **Photo display:** `Image.network(AppConfig.apiBaseUrl.replaceAll('/api','') + photoPath)` — the photo is served from the non-`/api` root by the static handler.
- Emulator note: OSM tiles and backend are both reachable; `google_maps_flutter` requires the API key and an internet connection.

### 10.4 Startup Order & Smoke Test

1. `docker compose up -d` (postgres + mailpit + ollama pull qwen3:4b).
2. `./gradlew bootRun` (or `docker compose up --build backend`).
3. Verify: `http://localhost:8025` (Mailpit UI), `http://localhost:8080/api/...` (health), `ollama list` shows `qwen3:4b`.
4. Run Flutter on emulator → register → read OTP in Mailpit → verify → login → book.

---

## 11. Assumptions & Open Questions

### Decisions Made Where HLD Was Silent

1. **Chat history persisted** (HLD open question #3): yes — `chat_sessions`/`chat_messages` used; a lazy single session per user in v1.
2. **Dismiss = soft suspend** (HLD open question #4): `status = SUSPENDED|BANNED`, data retained for analytics, listings deactivated, tokens rejected via DB status check.
3. **Rejection reason captured** (HLD open question #6): optional `reject_reason` on bookings, surfaced to the receiver.
4. **Map default:** `flutter_map` (OSM/Leaflet) with a `MapView` abstraction and `google_maps_flutter` behind a `--dart-define` flag (HLD open question #2).
5. **No refresh token** in v1: single 30-minute access JWT + DB status re-check per request (simplest that still supports dismissal revocation). Re-login after expiry.
6. **OTP hashing:** SHA-256 (not bcrypt) for cheap constant-time lookup at OTP scale; passwords remain bcrypt.
7. **Provider location** captured at registration (lat/lng + address); no live provider GPS (HLD §11 A3 confirmed).
8. **Provider specialization:** a provider can only create listings in their own registered category; any other category is rejected with `400 CATEGORY_MISMATCH` (consistent with HLD §5 "must pick category").

### Assumptions

1. Local, single-machine, single-user-of-interest workload; in-memory login throttle and full-table Haversine scans are acceptable.
2. One active OTP per (email, purpose) at a time; newer issue invalidates older UNUSED.
3. Map tiles require internet; backend and Ollama run offline on the host.
4. Photos are served by the backend static handler, so the app fetches them over `http://<host>` — Android's cleartext traffic must be enabled for local dev (`android:usesCleartextTraffic="true"` in debug manifest).
5. Single language (English) UI (HLD §11 A9).

### Open Questions (for later phases, non-blocking)

1. Should receiver-facing booking **cancellation** be restricted to the PENDING window only (current design), or allowed until provider start time?
2. Do we need a **refresh-token rotation** scheme, or is re-login acceptable for a final-year demo?
3. Should admin analytics include a **CSV export**, or is the on-screen summary sufficient for demo day?
4. Is a **real SMTP** (Gmail app password) preferred over Mailpit for the demo presentation, and is an internet-connected email inbox available on the demo machine?
5. Is `flutter_map` OSM tile loading acceptable on the demo network, or is a **pre-cached tile set** needed for an offline demo?
6. Should the provider's **availability calendar / working hours** be modeled in v2, or is immediate accept/reject enough?

---

*This document is the implementation reference for the Smart Local Service Application. It is fully consistent with `hld.md`; any change to HLD scope must be reflected here first.*
