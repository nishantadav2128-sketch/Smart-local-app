# Smart Local Service Application — High-Level Design (HLD)

| | |
|---|---|
| **Document Type** | High-Level Design (HLD) |
| **Project** | Smart Local Service Application |
| **Target Platform** | Android mobile (Flutter), local deployment |
| **Version** | 1.0 |
| **Related Documents** | LLD (Low-Level Design) — separate document |

---

## 1. Project Overview & Objectives

The **Smart Local Service Application** is a mobile-first platform that connects **Service Providers** (Electricians, Mechanics, Plumbers, LPG Gas Services, Maids, Grooming services, etc.) with **Service Receivers** within a local geographic radius. A backend **Admin** oversees the ecosystem by reviewing analytics, handling user reports, and dismissing (banning/suspending) non-compliant users.

This is a **final-year mega project** executed on a single local development machine (not deployed to cloud production).

### Objectives

- Enable role-based registration (Provider / Receiver) with OTP-verified email accounts.
- Allow Providers to create and manage service listings with price and description.
- Allow Receivers to search, book, and rate local services.
- Enforce a **3 KM service radius** using device GPS for location-based matching.
- Provide a **domain-restricted AI chatbot** (FAQ + app guidance) powered by a local LLM.
- Provide an **Admin dashboard** for analytics, report review, and user dismissal.
- Deliver a **modern, polished, mobile-first Flutter UI** on Android.

---

## 2. Scope

### 2.1 In-Scope

| Area | Description |
|---|---|
| **Mobile Client** | Android-only Flutter app (APK). No web, no iOS in v1. |
| **Authentication** | Email + password login, OTP email verification, OTP password reset. |
| **Profile Management** | Profile photo upload for both roles (stored on backend `/uploads`, path in DB). |
| **Service Listings** | Provider creates/edits listings (title, category, price, description). |
| **Booking Lifecycle** | Receiver books → Provider accepts/rejects → completion → rating. |
| **Location Matching** | Device GPS shared before booking; 3 KM radius constraint. |
| **AI Chatbot** | Spring AI + Ollama (Qwen3:4b) domain-restricted FAQ/guide bot for both roles. |
| **Admin Panel** | Analytics, report queue, user dismissal workflow. |
| **Static Category Icons** | Category icons bundled as Flutter assets, mapped to backend category enums. |
| **About / Contact Screens** | Static informational screens. |

### 2.2 Out-of-Scope (v1)

| Area | Rationale |
|---|---|
| iOS app | Local Android-only mega project; Flutter structure keeps iOS feasible later. |
| Web app | Mobile-only scope; web could reuse the API but is not built. |
| Real payments / in-app wallet | Not required for the final-year scope; bookings remain offline-confirmed. |
| Push notifications (FCM) | Replaced by in-app notifications + email via JavaMail (local-first). |
| Real-time chat between users | Booking-related messaging deferred; chatbot is in scope only. |
| Cloud deployment / CI-CD | Local Docker + emulator/device only. |
| Vehicle/hybrid map routing navigation | Only location selection and radius display needed. |
| Multi-language support | Single-language (English) UI in v1. |

---

## 3. System Architecture Diagram

The system is composed of the following communicating components:

```mermaid
flowchart TB
    subgraph Mobile["Mobile Layer (Flutter, Android only)"]
        UI["Flutter App UI<br/>(Material 3, bottom nav/drawer)"]
        MAP["Map Plugin<br/>(Google Maps or OSM/Leaflet)"]
        ASSETS["Static Category Icons<br/>(bundled assets)"]
        LOC["GPS / Location Service<br/>(geolocator plugin)"]
        CAM["Camera / Gallery<br/>(image_picker plugin)"]
        UI --- MAP
        UI --- LOC
        UI --- CAM
        UI --- ASSETS
    end

    subgraph Backend["Backend Layer (Spring Boot, localhost)"]
        REST["REST API Controllers<br/>(HTTPS/JSON)"]
        AUTH["Auth & JWT Module<br/>(OTP via JavaMail)"]
        SVC["Service Module<br/>(listings, booking, rating)"]
        ADM["Admin & Analytics Module"]
        AI["Spring AI Service<br/>(domain guard + prompt)"]
        FS["File Storage Service<br/>(/uploads on local disk)"]
        MAIL["JavaMail / SMTP<br/>(OTP & notifications)"]
        GEO["Geo Matching<br/>(Haversine / PostGIS)"]
        REST --> AUTH
        REST --> SVC
        REST --> ADM
        SVC --> GEO
        AUTH --> MAIL
        REST --> FS
        AI --> REST
    end

    subgraph Data["Data Layer"]
        PG[("PostgreSQL 16<br/>(Docker container)")]
        UPLOADS["Local /uploads directory<br/>(mounted volume)"]
        OLLAMA["Ollama service<br/>(Qwen3:4b local LLM)"]
    end

    subgraph External["External (optional free-tier)"]
        GMAPS["Google Maps API / OSM Tiles<br/>(HTTPS, mobile SDK key)"]
    end

    Mobile -- "HTTPS/JSON (REST)" --> REST
    MAP -- "Tile/map data (HTTPS)" --> GMAPS
    FS <--> UPLOADS
    REST --> PG
    AI -- "HTTP (Ollama API, localhost:11434)" --> OLLAMA
```

**Communication protocols:**
- Flutter ⇄ Spring Boot: **REST over HTTPS/HTTP** (JSON). No WebSocket required in v1; booking updates use polling/refresh + in-app email notifications.
- Spring Boot ⇄ PostgreSQL: JDBC (Docker-internal network).
- Spring AI ⇄ Ollama: local HTTP on `localhost:11434` (no TLS, loopback only).
- Spring Boot ⇄ SMTP: SMTP/STARTTLS via JavaMailSender (local SMTP like Mailpit/GreenMail, or real SMTP).
- Flutter ⇄ Maps: HTTPS to the chosen map provider SDK (Google Maps SDK or OSM tiles via Flutter plugin).

---

## 4. High-Level Component Breakdown

### 4.1 Frontend (Flutter — Android)

| Module | Responsibility | Key Concerns |
|---|---|---|
| **Auth Module** | Welcome → Login/Signup screens, role + category selection, OTP verification, password reset. | Form validation, secure token storage (`flutter_secure_storage`). |
| **Home / Navigation** | Post-auth home with bottom nav or drawer (role-aware). | Responsive layout, role-based routes. |
| **Profile Module** | View/edit profile, upload photo. | Camera/gallery runtime permissions. |
| **Provider Module** | Manage listings (CRUD), view/accept/reject booking requests, own rating & job count. | State updates after booking actions. |
| **Receiver Module** | Search services by category + location, share GPS + address + description, book. | Permission prompt, location accuracy check. |
| **Booking & Rating** | Booking status screen, post-completion rating. | Guards to prevent duplicate ratings. |
| **Chatbot Module** | Chat UI hitting the backend AI endpoint. | Streaming-friendly response display; domain-refusal messaging. |
| **Admin Module** | Analytics dashboard, report queue, dismiss users. | Elevated role gates. |
| **Asset/Icons** | Static mapping of category enums → bundled icon assets. | No upload path; mapping mirrored from backend category enum. |
| **Utility** | HTTP client, JWT interceptor, error handling, theme. | Centralized `api_base` config for emulator/local IP. |

**Mobile runtime permissions required:** Camera, Gallery/Photos, Location (coarse + fine), and (optional) Internet/network state.

### 4.2 Backend (Spring Boot — monolithic)

A **single Spring Boot modular monolith** is chosen over microservices.

**Justification:** The project is a local, single-machine final-year mega project. A modular monolith keeps deployment trivial (one JAR + one container), avoids distributed-system overhead, and still preserves clean package boundaries (auth, user, listing, booking, rating, admin, ai, file, mail). This is the pragmatic choice for local scope; packages map 1:1 to future microservices if ever scaled.

| Module | Responsibility |
|---|---|
| **Auth & User** | Registration (with role), OTP generation/verification, login (JWT), password reset, profile management. |
| **Service Listing** | CRUD for provider listings; category enum; category icon resolution is client-side only. |
| **Booking** | Create/accept/reject/complete bookings; 3 KM validation; job counters. |
| **Rating** | Post-completion ratings; aggregate rating stored/derived for provider. |
| **Search & Geo** | Search by category + location; Haversine-based 3 KM radius filtering (PostGIS optional). |
| **Report & Admin** | Report submission, review queue, dismiss/ban workflow, analytics aggregation. |
| **AI Service** | Spring AI wrapper + domain guard + prompt template; Ollama (Qwen3:4b) adapter. |
| **File Storage** | Profile photo upload validation, save to `/uploads`, store relative path. |
| **Mail Service** | JavaMailSender for OTP email, booking notifications, admin alerts. |
| **Notification** | In-app status feed/email notifications on booking events. |

### 4.3 AI Service (Spring AI + Ollama)

- Spring AI `ChatClient` (or `ChatModel` bean) configured with `OllamaChatModel`, model `qwen3:4b`, host `http://localhost:11434`.
- A **domain guard** step: classify/constrain the prompt to FAQ + app guidance (allowed topics list). Out-of-domain queries are refused with a friendly fallback message.
- System prompt template binds known FAQ entries, service categories, and booking/usage guidance; retrieval is template-based in v1 (no vector store).
- Response returned to the Flutter chatbot screen.

### 4.4 File Storage Service

- Uploads saved under `{APP_HOME}/uploads/{userType}/{userId}/...` on the **backend local filesystem**.
- DB stores only the **relative path/reference** (e.g. `/uploads/provider/42/photo.jpg`).
- Validation: MIME allow-list (JPEG/PNG/WebP), max size (e.g. 5 MB), dimension sanity, filename sanitization.

### 4.5 Notification / Email Service

- `JavaMailSender` for transactional emails: OTP codes, booking accepted/rejected, admin notifications.
- For local dev without a real SMTP, a local SMTP capture server (e.g., Mailpit or GreenMail in Docker) is used so OTPs are inspectable in a web UI.

---

## 5. Actor & Role Design

| Capability | Service Provider | Service Receiver | Admin |
|---|---|---|---|
| Register with role + category | ✅ (must pick category) | ✅ | Seed account |
| Login / logout / reset password | ✅ | ✅ | ✅ |
| Profile + photo upload | ✅ | ✅ | ✅ |
| Create/manage service listings | ✅ | ❌ | ❌ (view-only) |
| Search & browse services | ✅ | ✅ | ❌ (via dashboard) |
| Book a service (GPS + address + description) | ❌ (receives requests) | ✅ | ❌ |
| Accept/reject bookings | ✅ | ❌ | ❌ (view) |
| Mark job complete | ✅ | ✅ (confirm) | ❌ |
| Rate the provider post-service | ❌ | ✅ | ❌ |
| View own rating & job count | ✅ | ✅ (services received count) | ❌ |
| Chat with AI bot | ✅ | ✅ | ❌ |
| Report a user | ✅ | ✅ | ❌ |
| Review reports & dismiss users | ❌ | ❌ | ✅ |
| View analytics (providers/receivers) | ❌ | ❌ | ✅ |

**Notes**
- Admin is a seeded/derived role in the same Flutter app; the app shows an **Admin Dashboard** route only when `role == ADMIN`. This keeps a single codebase (justified in §8).
- Dismiss (ban/suspend) → user token revoked, login blocked, listings hidden from search.
- A Provider can only manage listings in their own registered service category (specialization); any other category is rejected with a `CATEGORY_MISMATCH` error (detailed in LLD §3.4/§5.2/§9).
- Admin user listing can filter providers by category (combines with role/status filters); unknown categories are rejected with `INVALID_CATEGORY` (detailed in LLD §3.8/§5.2).

---

## 6. High-Level Data Flow Diagrams

### 6.1 Registration + OTP Verification Flow

```mermaid
sequenceDiagram
    participant U as Flutter App
    participant B as Spring Boot
    participant M as JavaMail/SMTP
    participant D as PostgreSQL

    U->>B: POST /register (name, email, pwd, role, category?)
    B->>D: Create user (status=PENDING, hashed pwd)
    B->>B: Generate OTP (hash + expiry 10 min)
    B->>M: Send OTP email
    M-->>U: Email delivered (user inbox)
    U->>B: POST /verify-otp (email, otp)
    B->>D: Validate OTP + expiry, mark ACTIVE
    B-->>U: Success → redirect to Login
    U->>B: POST /login → JWT issued
```

### 6.2 Login Flow

```mermaid
sequenceDiagram
    participant U as Flutter App
    participant B as Spring Boot
    participant D as PostgreSQL

    U->>B: POST /login (email, password)
    B->>D: Fetch user (status check: ACTIVE, not dismissed)
    alt Invalid credentials or dismissed
        B-->>U: 401 error
    else Valid
        B->>B: Verify bcrypt hash, issue JWT (role embedded)
        B-->>U: JWT + user profile (role, category, photo path)
    end
    U->>U: Store JWT securely; route to role-aware Home
```

### 6.3 Profile Photo Upload Flow

```mermaid
sequenceDiagram
    participant U as Flutter App
    participant B as Spring Boot
    participant F as /uploads dir
    participant D as PostgreSQL

    U->>U: Pick image (camera/gallery) with permission
    U->>B: Multipart POST /profile/photo (JWT auth)
    B->>B: Validate MIME, size, dimensions; sanitize filename
    B->>F: Save file to /uploads/{role}/{userId}/photo.ext
    B->>D: UPDATE profile SET photo_path = <relative path>
    B-->>U: Return photo URL/path
    U->>U: Update cached profile image
```

### 6.4 Booking Request → Accept/Reject Flow

```mermaid
sequenceDiagram
    participant R as Receiver
    participant B as Spring Boot
    participant P as Provider
    participant M as JavaMail
    participant D as PostgreSQL

    R->>B: Search by category + location (lat,lng)
    B->>B: Filter providers within 3 KM (Haversine)
    B-->>R: Candidate providers (within radius)
    R->>B: POST /bookings (providerId, lat, lng, address, description)
    B->>D: Save booking (status=PENDING); validate 3 KM
    B->>M: Notify provider by email
    B-->>R: Booking submitted
    P->>B: GET /provider/bookings (pending list)
    P->>B: POST /bookings/{id}/accept | /reject
    B->>D: Update status (ACCEPTED / REJECTED)
    B->>M: Notify receiver by email
    B-->>P: Action confirmed
    P->>B: POST /bookings/{id}/complete
    B->>D: Mark COMPLETED; increment provider job count & receiver count
```

### 6.5 Chatbot Query Flow

```mermaid
sequenceDiagram
    participant U as Flutter (Chatbot UI)
    participant B as Spring Boot
    participant A as Spring AI Service
    participant O as Ollama (Qwen3:4b)

    U->>B: POST /chat (message)
    B->>A: Guard & enrich prompt (domain check)
    alt Out-of-domain query
        A-->>B: Refusal message (no LLM call)
    else In-domain
        A->>O: Ollama HTTP /api/generate or chat (qwen3:4b)
        O-->>A: LLM response
    end
    A-->>B: Response text
    B->>B: Optionally persist ChatSession
    B-->>U: Chat reply
```

### 6.6 Admin Report / Dismiss Flow

```mermaid
sequenceDiagram
    participant T as User (reporter)
    participant B as Spring Boot
    participant A as Admin (Flutter Admin UI)
    participant D as PostgreSQL

    T->>B: POST /reports (targetUserId, reason)
    B->>D: Save report (status=OPEN)
    A->>B: GET /admin/reports (open queue)
    A->>B: GET /admin/users/{id} (verify evidence)
    A->>B: POST /admin/users/{id}/dismiss (ban/suspend)
    B->>D: Set status=SUSPENDED/BANNED, resolve report
    B->>B: Revoke active tokens; hide listings from search
    A->>B: GET /admin/analytics (providers, receivers, jobs, ratings)
    B-->>A: Analytics dashboard
```

---

## 7. High-Level Entity Overview

> Domain-level entities only — full schema (columns, types, indexes) is in the LLD.

| Entity | Description | Key Attributes (conceptual) |
|---|---|---|
| **User** | Base account with login + profile | id, name, email, hashedPassword, role, status, photoPath, createdAt |
| **ServiceProvider** | Provider profile (1:1 with User) | userId, category, serviceRadiusKm (3), rating, jobCount |
| **ServiceReceiver** | Receiver profile (1:1 with User) | userId, servicesReceivedCount |
| **ServiceListing** | A provider's offered service | providerId, category, title, price, description, active |
| **ServiceCategory** | **Enum-based** domain categories | code, displayName (icons resolved client-side from assets, not uploaded) |
| **Booking** | A service request | receiverId, listingId, providerId, status (PENDING/ACCEPTED/REJECTED/COMPLETED), address, description, lat, lng, timestamps |
| **Rating** | Post-completion rating | bookingId, receiverId, providerId, stars, comment |
| **Report** | User complaint | reporterId, targetUserId, reason, status (OPEN/RESOLVED) |
| **Otp** | Email verification / reset code | email, hashedCode, purpose, expiry, used |
| **ChatSession / ChatMessage** | Chatbot conversation (optional persistence) | userId, role, content, timestamp |
| **ProfilePhoto** | Path reference (may be a column on User) | path, mimeType, size, uploadedAt |

**Category enum examples:** ELECTRICIAN, MECHANIC, PLUMBER, LPG_GAS, MAID, GROOMING, (extensible). Flutter maps each enum to a bundled icon asset.

---

## 8. Technology Stack Justification

| Technology | Choice | Justification |
|---|---|---|
| **Frontend** | Flutter (Android) | Single Dart codebase, rich Material design, excellent plugins for camera, gallery, GPS, maps, and secure storage; APK build is simple for a local mega project. |
| **Backend** | Spring Boot | Mature REST framework, first-class JavaMail and Spring AI integration, embedded server (single JAR), huge ecosystem for validation/security. |
| **Database** | PostgreSQL in Docker | Robust relational DB with `earthdistance`/PostGIS-friendly geo queries; Docker keeps setup reproducible on the local machine. |
| **AI Chatbot** | Spring AI + Ollama (Qwen3:4b) | Runs fully offline on the local machine (no API keys/cost), Qwen3:4b is small enough for laptop inference while giving usable conversational FAQ responses; Spring AI standardizes the integration. |
| **Email/OTP** | JavaMailSender (SMTP) | Built into Spring Boot; local SMTP capture (Mailpit/GreenMail) makes OTP delivery testable offline. |
| **Maps** | Google Maps (Flutter SDK) with OSM/Leaflet fallback | Free alternative (OSM) avoids API keys while covering radius + pin-picking; Google Maps SDK chosen if key available for better UX. Both are Flutter plugin based. |
| **Auth** | bcrypt + JWT + OTP | Industry-standard local-safe combo; OTP adds email-verified identity for a real-world touch without SMS costs. |
| **File storage** | Local `/uploads` + path in DB | Matches the no-cloud constraint; avoids binary blobs in DB. |

---

## 9. Non-Functional Requirements

### 9.1 Mobile UI/UX Quality Bar

- Material 3 theme, consistent color palette + typography scale.
- Touch targets ≥ 48×48 dp; responsive layouts for phone and small tablet widths.
- Loading skeletons/spinners, empty states, and error/retry states on all screens.
- Bottom navigation or drawer with role-aware tabs; splash → welcome → auth → home flow.
- Category icons rendered from bundled assets mapped by enum.

### 9.2 Performance (Local Deployment)

- REST API p95 latency < 500 ms for CRUD on localhost (excluding LLM inference).
- Chatbot reply streaming/latency acceptable for a local LLM (target < 10 s); show "thinking" state.
- Profile photo uploads processed locally; thumbnails generated to keep lists light.
- Simple caching of static category/icon mapping; no heavy indexing needed at this scale.

### 9.3 Security

| Concern | Approach |
|---|---|
| Password storage | bcrypt (Spring Security `BCryptPasswordEncoder`). |
| OTP | Random 6-digit, hashed at rest, **10-minute expiry**, single-use, rate-limited resend. |
| Session/Auth | JWT (signed, short-lived) with role claim; middleware revocation on dismissal. |
| API protection | Role-based access control on endpoints (Provider/Receiver/Admin). |
| File uploads | MIME allow-list (JPEG/PNG/WebP), size limit 5 MB, filename sanitization, stored outside web root. |
| Mobile runtime permissions | Request camera/gallery/location at point of use with rationale strings; graceful deny handling. |
| Transport | HTTPS in production-like config; local dev over HTTP on LAN/emulator (documented). |

### 9.4 Scalability Caveats

- **Local-only** deployment; single Spring Boot JAR + single PostgreSQL container.
- 3 KM radius via Haversine formula in-app query (fine for hundreds/thousands of providers); PostGIS available as an upgrade path but not required.
- LLM inference on the same machine; concurrent bot requests are limited to avoid CPU exhaustion (e.g., queue/single concurrency).

### 9.5 Location Accuracy / Geofencing Approach

- Receiver shares GPS (lat/lng) at booking time (accuracy threshold, e.g. ≤ 100 m, with retry prompt).
- Provider location fixed to provider's saved address/coordinates.
- **Radius calculation:** Haversine formula between provider and receiver coordinates; bookings outside 3 KM are rejected at the API. PostGIS `ST_DWithin` may be used instead if enabled in the container.

### 9.6 Offline / Connectivity Handling

- App requires network for all core flows; **graceful offline states** with cached read-only data (profile, category icons).
- Timeouts + retry dialogs on API calls; booking submission is not queued offline in v1 (documented limitation).
- OTP email and chatbot require connectivity.

---

## 10. Deployment View (Local Setup)

```mermaid
flowchart LR
    subgraph Docker["Docker Compose (localhost)"]
        PG[("postgres:16 container")]
        MAILC["Mailpit / GreenMail container<br/>(SMTP capture UI)"]
        OLL["Ollama service<br/>(host:11434)"]
    end
    APP["Spring Boot (JAR)<br/>localhost:8080"]
    UPL["/uploads (local mounted dir)"]
    FLUT["Flutter Android app<br/>(emulator or device)"]
    MAPS["Map provider (Google/OSM)"]

    APP --> PG
    APP --> MAILC
    APP --> UPL
    APP --> OLL
    FLUT -- "http://<host-ip>:8080 (REST)" --> APP
    FLUT --> MAPS
```

### 10.1 Components on the Local Machine

| Component | How it runs | Notes |
|---|---|---|
| PostgreSQL | `docker compose up` (port 5432) | Persisted via named volume. |
| Mail capture | Mailpit or GreenMail container (port 8025 UI / 1025 SMTP) | OTP emails viewable in browser. |
| Ollama | Local service (or container) on `localhost:11434` | `ollama pull qwen3:4b`. |
| Spring Boot | `./gradlew bootRun` or `docker run` of built image | Config via `application.yml` + `.env`. |
| `/uploads` | Local directory (host-mounted) | Not in web root; referenced by relative paths in DB. |
| Flutter app | `flutter run` on emulator or USB device | Emulator uses `10.0.2.2:8080`; physical device uses PC LAN IP. |

### 10.2 Connectivity Matrix

| Client | Backend URL |
|---|---|
| Android Emulator | `http://10.0.2.2:8080` |
| Physical device (same Wi-Fi) | `http://<PC-LAN-IP>:8080` |

- Backend binds `0.0.0.0` on the LAN interface; firewall allows inbound 8080.
- OTP emails inspected via Mailpit UI (no real inbox needed during development).

### 10.3 Environment Configuration Overview

| Property | Value (local) |
|---|---|
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/smart_service` |
| Ollama host | `http://localhost:11434` |
| Spring AI model | `qwen3:4b` |
| SMTP host/port | localhost:1025 (Mailpit) |
| `app.uploads.dir` | `./uploads` |
| JWT secret / expiry | env-provided; e.g. 30 min access |
| Flutter API base | compile-time / runtime config per environment (emulator vs device) |

---

## 11. Assumptions & Open Questions

### Assumptions

1. **Single machine, local-only**: no cloud, no production traffic, no horizontal scaling.
2. **Android is the only release target**; iOS/web are deliberately excluded in v1.
3. **Provider location** is treated as static (from registration/address) rather than live GPS; only the Receiver shares live GPS at booking time.
4. **Admin** uses the same Flutter app with an Admin role (single codebase, role-gated UI) to avoid maintaining a second interface.
5. **Category icons are static Flutter assets** mapped to backend category enums; no user-uploaded category imagery.
6. **No real-time messaging between users**; booking notifications travel via email + in-app refresh.
7. **Ollama runs on the same machine** as the backend; latency is acceptable for a local final-year demo.
8. **One OTP delivery channel** (email only, via JavaMail); no SMS gateway.
9. **English-only UI** in v1.

### Open Questions

1. Should Providers also be able to **share live GPS** for matching, or is the static provider location sufficient?
2. Google Maps SDK vs OSM/Leaflet — does the project have a Google API key available, or should OSM be the default to avoid key management?
3. Is a **chat history** requirement (persisted ChatSession) needed, or is a stateless chatbot acceptable?
4. Should dismissed users be **hard-deleted** or soft-suspended (data retained for analytics)?
5. Does the Admin dashboard need any **export** (CSV/PDF) of analytics, or is on-screen display enough?
6. Should booking rejection include a **reason/message** that the receiver sees?
7. Is a real SMTP account (e.g., Gmail app password) desired for demo day, or is local Mailpit/GreenMail acceptable?

---

*This document covers the high-level design. Detailed database schema, REST endpoint specifications, class/module design, and Flutter screen specifications belong to the separate LLD document and must stay consistent with the decisions above.*
