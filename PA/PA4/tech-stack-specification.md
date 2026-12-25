# Comprehensive Tech Stack Specification — FinSync Platform

> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*  
> *Document Scope: Part B (`S4-02`, synchronized with PA5 `main` `10a26af`) — FinSync (Group 04)*  
> *Technology Coverage: Android Jetpack Compose (`Kotlin 2.2.10`), React Web (`React 19.2.0` + `TypeScript ~5.9.3` + `Vite ^7.3.0`), Spring Boot `4.1.1` / Java `21` LTS, PostgreSQL `16` (Flyway `V1`–`V10`), Redis `7`, FastAPI `0.2.0` AI Microservice, Google Gemini API (`gemini-2.5-flash`), Docker Compose v2.*

---

## 1. Purpose, Scope, and Code-to-Architecture Conformance Principles
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

This specification documents the complete technology stack powering the **FinSync** personal finance, group expense splitting, administration, and AI financial advisory ecosystem as consolidated on **`main` (`10a26af`)** for **PA5-2026** (incorporating the PA4 Build 2 baseline plus all PA5 Build 3 additions; see [PA5 Changes](../PA5/Changes.md)).

To guarantee strict **Code-to-Architecture Conformance**, every technology entry is classified strictly against verified build manifests and runtime files in `src/` (`src/backend/pom.xml`, `src/backend/Dockerfile`, `src/mobile/gradle/libs.versions.toml`, `src/mobile/app/build.gradle.kts`, `src/admin-web/package.json`, `src/ai-service/pyproject.toml`, and `docker-compose.yml`):
1. **Implemented Runtime Baseline (`main` `10a26af`):** Actively compiled, containerized, and executed components in `src/`.
2. **Optional / External Cloud Integrations:** Configurable external providers (`Google Gemini API` / OpenAI-compatible LLM, optional SMTP server) with deterministic local fallbacks when credentials or hosts are absent.

---

## 2. Multi-Tier Tech Stack Architecture Overview
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

```mermaid
flowchart TB
    subgraph ClientLayer["Client Tier (Presentation & Edge)"]
        Android["Android App [Implemented]<br/>Kotlin 2.2.10 · Compose BOM 2026.02.01<br/>Material 3 · Retrofit 2.11.0 · HttpURLConnection<br/>compileSdk 37 · AuthSessionStore (memory)"]
        ReactWeb["Admin Web Portal [Implemented]<br/>React 19.2.0 · TypeScript ~5.9.3<br/>Vite ^7.3.0 · Native fetch · Playwright ^1.58.0"]
    end

    subgraph AppLayer["Application & Business Logic Tier"]
        Backend["Spring Boot API [Implemented]<br/>Java 21 LTS · Spring Boot 4.1.1<br/>Spring Security + Nimbus HS256 JWT<br/>JPA · Flyway · OpenAPI 3.0.2"]
        AIService["AI Microservice [Implemented]<br/>Python >= 3.10 (3.12-slim) · FastAPI 0.2.0<br/>Uvicorn · Pydantic >= 2.7 · httpx >= 0.27"]
    end

    subgraph DataLayer["Data, Caching & Secret Tier"]
        Postgres[("PostgreSQL 16 [Implemented]<br/>postgres:16-alpine · Port 5432<br/>Flyway V1..V10 · 23 Tables · NUMERIC(19,2)")]
        Redis[("Redis 7 [Implemented]<br/>redis:7-alpine · Port 6379<br/>AOF + noeviction · JWT Denylist & AI Lua Limit")]
        InitSecrets["Secret Bootstrap [Implemented]<br/>init-secrets (alpine:3.21)<br/>/run/finsync/* read-only mount"]
    end

    subgraph ExternalLayer["External Providers"]
        Gemini["External LLM Provider [Implemented]<br/>Google Gemini (gemini-2.5-flash) /<br/>OpenAI-compatible (PII-Stripped + BASIC Fallback)"]
        SMTP["SMTP Server [Optional]<br/>JavaMail Password Reset"]
    end

    Android -->|"HTTP/HTTPS REST JSON<br/>Bearer JWT (:8080)"| Backend
    ReactWeb -->|"HTTP REST JSON + ADMIN_WEB JWT<br/>Vite /api/v1 proxy -> :8080"| Backend
    InitSecrets -.->|"DB_PASSWORD · JWT_SECRET<br/>AI_SERVICE_TOKEN"| Backend
    InitSecrets -.->|"DB_PASSWORD"| Postgres
    InitSecrets -.->|"AI_SERVICE_TOKEN"| AIService
    Backend -->|"JDBC / TCP<br/>Port 5432"| Postgres
    Backend -->|"RESP / TCP<br/>Port 6379"| Redis
    Backend -->|"HTTP JSON + X-Internal-Token<br/>Port 8001 (30s + 1 retry)"| AIService
    AIService -->|"HTTPS REST JSON<br/>CAT_*/GOAL_* only"| Gemini
    Backend -.->|"SMTP (if configured)"| SMTP

    classDef client fill:#efeaff,stroke:#6b55a4,color:#17122d
    classDef app fill:#e7f4fb,stroke:#39728b,color:#142e3b
    classDef data fill:#eef5ed,stroke:#52754e,color:#20361e
    classDef external fill:#f4f4f7,stroke:#696674,color:#25232c
    class Android,ReactWeb client
    class Backend,AIService app
    class Postgres,Redis,InitSecrets data
    class Gemini,SMTP external
```

### Summary Technology Matrix

| Subsystem / Layer | Technology & Verified Version | Status (`main` `10a26af`) | Primary Responsibility |
| :--- | :--- | :--- | :--- |
| **Mobile Client** | Kotlin `2.2.10`, AGP `9.4.1`, Gradle `9.6.0`, Compose BOM `2026.02.01`, Material 3, Retrofit `2.11.0`, `HttpURLConnection`, `compileSdk 37`, `minSdk 26` | **Implemented** (`src/mobile/`) | Native Android client for Auth, Wallets, Personal Transactions (7s Undo), Transfers, Budgets, Savings, Groups, Debt Simplification, PDF/XLSX Export & AI Advisor |
| **Web Admin Portal** | React `19.2.0`, TypeScript `~5.9.3`, Vite `^7.3.0`, native `fetch`, custom CSS (`styles.css`), Playwright `^1.58.0` | **Implemented** (`src/admin-web/`) | Administrative SPA for non-private telemetry, user search & lock/unlock, default system categories, and `USD/VND` reference exchange rates |
| **Backend Core API** | Java `21` LTS, Spring Boot `4.1.1`, Spring Security + Nimbus JOSE (`oauth2-jose`), Spring Data JPA, Spring Mail, Jackson 3, SpringDoc OpenAPI `3.0.2` | **Implemented** (`src/backend/`) | Stateless REST API across **17 controllers**, **17 service interfaces**, **32 `service.impl` classes**, ACID locking, PDF/XLSX export & AI orchestration |
| **Relational Database** | PostgreSQL `16` (`postgres:16-alpine`), Flyway Core & PostgreSQL | **Implemented** (`docker-compose.yml`, `V1`–`V10`) | Authoritative RDBMS across **23 tables** with `NUMERIC(19,2)` currency precision, `JSONB` snapshots (`ai_analyses`, `admin_audit_logs`), and `ON DELETE RESTRICT` integrity |
| **In-Memory Cache & Rate Limiter** | Redis `7` (`redis:7-alpine`, AOF + `noeviction`) | **Implemented** (`docker-compose.yml`, `TokenBlacklist`, `AiRateLimiter`) | Immediate JWT `jti` revocation denylist (`auth:deny:access:{jti}`) and atomic Lua daily AI quota limiter (`ai:rate:{userId}:{yyyy-MM-dd}`) |
| **AI Microservice & LLM** | Python `>=3.10` (`python:3.12-slim`), FastAPI `>=0.111.0` (`0.2.0`), Uvicorn `>=0.30.0`, Pydantic `>=2.7.0`, `httpx >=0.27.0`; Google Gemini `gemini-2.5-flash` / OpenAI-compatible `gpt-4o-mini` | **Implemented** (`src/ai-service/`) | Isolated internal microservice validating `X-Internal-Token`, forwarding anonymized `CAT_*`/`GOAL_*` aggregates to LLM providers with deterministic `BASIC` fallback |
| **Attachment Metadata** | PostgreSQL `transaction_attachments` (`storage_key`, `original_name`, `content_type`, `size_bytes`, `sort_order`) | **Implemented (Metadata Only)** | Stores attachment descriptors under `/api/v1/transactions/{id}/attachments` (no external AWS S3/Cloudinary BLOB bucket in `main`) |
| **Container & Secret Bootstrap** | Docker Compose v2, `init-secrets` (`alpine:3.21`), Maven `3.9.9`, Eclipse Temurin `21-jre-alpine` | **Implemented** (`docker-compose.yml`) | 5-service orchestration (`init-secrets`, `postgres`, `redis`, `backend`, `ai-service`) generating 256-bit random runtime secrets cleanly |

---

## 3. Detailed Technology Specifications
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

### 3.1. Android Jetpack Compose (`src/mobile/`)
* **Implementation Status:** Implemented under `src/mobile/`.
* **Build & Platform Configuration (`gradle/libs.versions.toml`, `gradle-wrapper.properties`, `app/build.gradle.kts`):**
  * **Language & Toolchain:** Kotlin `2.2.10` (`org.jetbrains.kotlin.plugin.compose`), Android Gradle Plugin `9.4.1`, Gradle `9.6.0`.
  * **SDK Targets:** `compileSdk = 37`, `targetSdk = 37`, `minSdk = 26` (Android 8.0+).
  * **Declarative UI Framework:** Jetpack Compose BOM `2026.02.01`, Material 3 (`androidx.compose.material3:material3`), `androidx.activity:activity-compose:1.8.2`, `androidx.lifecycle:lifecycle-runtime-compose:2.9.4`, `androidx.lifecycle:lifecycle-viewmodel:2.9.4`.
  * **State Management & Navigation:** Unidirectional Data Flow (UDF) with `StateFlow` and `rememberSaveable` / `rememberSaveableStateHolder` across four main destinations in `FinSyncApp.kt` (`Overview`, `Wallets`, `Groups`, `Reports`) routed from composition root `MainActivity.kt` (no Navigation Compose `NavController`).
  * **Networking & Serialization:** Dual HTTP transport matching PA4 + PA5 integration:
    * `AccountHttp` (`HttpURLConnection` on `Dispatchers.IO` + `org.json.JSONObject`) reused by `HttpAuthRepository`, `ServerGroups`, and `AiAdvisorScreen` with serialized refresh-token renewal and session-family verification.
    * `Retrofit 2.11.0` + `OkHttp` (`PersonalApi` inside `ServerPersonal.kt`) powering personal wallets, transactions (7s Undo), internal transfers, budgets, savings goals/contributions, and binary `.pdf`/`.xlsx` report downloads via Android Storage Access Framework (`ServerExportScreen`).
  * **Session Storage (`AuthSessionStore`):** Access and refresh tokens remain strictly in process memory (`AuthSessionStore` in `AuthSession.kt`, redacted in `toString()`); persistent local preferences (`LocalProfileStore`) and atomic device group files (`FileGroupLedgerStore` via `AtomicFile`) never store credentials. *(Note: earlier PA4 prototype `bank/` capture files were removed in `b17c7bb`).*
  * **Testing Stack:** `junit:4.13.2`, `androidx.test.ext:junit:1.1.5`, `androidx.test:runner:1.5.2`, `androidx.compose.ui:ui-test-junit4`.

### 3.2. React + TypeScript Admin Web Portal (`src/admin-web/`)
* **Implementation Status:** Implemented under `src/admin-web/`.
* **Build & Dependency Configuration (`package.json`, `vite.config.ts`):**
  * **Core UI Library:** **React `19.2.0`** (`react`, `react-dom`) SPA rendered from `src/main.tsx` $\rightarrow$ `src/App.tsx`.
  * **Language & Bundler:** **TypeScript `~5.9.3`** (`tsc --noEmit`) compiled by **Vite `^7.3.0`** serving development proxy `/api/v1 -> http://127.0.0.1:8080` on `127.0.0.1:5173`.
  * **Styling & HTTP Transport:** Semantic custom stylesheet (`src/styles.css` — no TailwindCSS) and typed native **`fetch`** client (`AdminApi` in `src/api.ts` — no Axios) keeping JWTs strictly in memory, issuing `clientType = "ADMIN_WEB"` login checks, auto-refreshing `401` tokens safely, and forcing sign-out on expired/locked sessions.
  * **E2E Verification:** **Playwright `^1.58.0`** (`npm run test:e2e`, `playwright.config.ts`).
* **Functional Modules (`src/screens.tsx`):**
  * `Overview`: Non-private system telemetry counters (`/api/v1/admin/telemetry`).
  * `Users`: Search/status filtering and lock/unlock workflow with mandatory non-blank reason (`/api/v1/admin/users/**`).
  * `Categories`: System default `INCOME`/`EXPENSE` taxonomy CRUD, optimistic `@Version` edits, archive/restore (`/api/v1/admin/categories/**`).
  * `ExchangeRates`: Append-only reference `USD/VND` rate management & history (`/api/v1/admin/exchange-rates`).

### 3.3. Spring Boot 4 & Java 21 (`src/backend/`)
* **Implementation Status:** Implemented under `src/backend/`.
* **Runtime & Build Configuration (`pom.xml`, `Dockerfile`):**
  * **JDK & Build:** **Java 21 LTS** (`<java.version>21</java.version>`), multi-stage container build on `maven:3.9.9-eclipse-temurin-21-alpine` producing `/app/app.jar` on `eclipse-temurin:21-jre-alpine` running as non-root `appuser` (`10001:10001`).
  * **Framework:** **Spring Boot `4.1.1`** (`spring-boot-starter-parent:4.1.1`) exposing Spring MVC REST APIs on port `8080` under `/api/v1/**`.
* **Core Modules & Engineering Patterns:**
  * `spring-boot-starter-webmvc` & Jackson 3 (`tools.jackson.databind.*`, `fail-on-unknown-properties=true`).
  * `spring-boot-starter-security` + `spring-security-oauth2-jose`: Stateless filter chain (`SessionCreationPolicy.STATELESS`), CORS configuration for Admin Web origins, **`BCryptPasswordEncoder(12)`**, **Nimbus JOSE (`NimbusJwtEncoder` / `NimbusJwtDecoder`)** HMAC-SHA256 (`HS256`) JWTs, `SessionValidator` live Postgres status/role verification on every request, and `ROLE_ADMIN` guard on `/api/v1/admin/**`. *(No Google OAuth2 social login or JJWT dependency is active in `main`.)*
  * `spring-boot-starter-data-jpa` & `spring-boot-starter-flyway`: `ddl-auto=validate`, `open-in-view=false`, Flyway `V1`–`V10`.
  * `spring-boot-starter-mail`: `SmtpPasswordResetNotifier` supporting optional SMTP reset delivery (safe redacted log fallback when `spring.mail.host` is unset).
  * `springdoc-openapi-starter-webmvc-ui:3.0.2`: OpenAPI spec (`/v3/api-docs`) and Swagger UI (`/swagger-ui.html`) configured via `OpenApiConfig` (`bearerAuth` scheme).
  * **Financial & Export Engines:** `MoneyValidation` (`VND` scale `0`, `USD` scale `<= 2`), `IdempotencySupport` (`requestId` + SHA-256 `requestHash`), `ExpenseSplitCalculator` (4-mode minor-unit largest-remainder splitter), `DebtSimplificationEngine` ($O(V \log V)$ greedy two-heap), `BudgetAndSavingsMath` (§4.5 reserve guardrails), `ReportExportSupport` (zero-dependency PDF 1.4 & OOXML `.xlsx` exporter), `ExchangeRateMath`, `NotificationEmitter`, and `AiAdvisoryEngine`.

### 3.4. PostgreSQL 16 (`postgres:16-alpine` & Flyway `V1`–`V10`)
* **Implementation Status:** Implemented in `docker-compose.yml` (`postgres`) and `src/backend/src/main/resources/db/migration/`.
* **Container & Connection:** `postgres:16-alpine`, database `FinSync`, user `finsync`, password read from `/run/finsync/DB_PASSWORD` provisioned by `init-secrets`, persistent volume `demo_postgres_data`, internal port `5432`, healthcheck `pg_isready -h 127.0.0.1 -U finsync -d FinSync`.
* **Schema Evolution (`V1`–`V10`, `23` tables total):**
  * `V1__create_account_tables.sql` *(PA3)*: `users`, `auth_sessions`.
  * `V2__create_group_expense_tables.sql` *(PA4)*: `categories`, `groups`, `group_members`, `group_invitations`, `group_wallets`, `group_expenses`, `group_fund_entries`, `group_expense_splits`, `settlements`.
  * `V3__seed_default_categories.sql` *(PA4)*: Seeds 8 default `EXPENSE` and 3 `INCOME` categories deterministically.
  * `V4__create_password_reset_tokens.sql` *(PA5)*: `password_reset_tokens`.
  * `V5__create_personal_finance_tables.sql` *(PA5)*: `personal_wallets`, `personal_transactions`, `transaction_attachments`, `wallet_transfers`.
  * `V6__create_budget_and_savings_tables.sql` *(PA5)*: `budgets`, `savings_goals`, `savings_contributions`.
  * `V7__create_notifications_table.sql` *(PA5)*: `notifications`.
  * `V8__create_admin_audit_logs_table.sql` *(PA5)*: `admin_audit_logs`.
  * `V9__create_ai_analyses_table.sql` *(PA5)*: `ai_analyses` + `ALTER TABLE notifications` FK.
  * `V10__create_exchange_rates_table.sql` *(PA5)*: `exchange_rates` + initial `1 USD = 25000 VND` seed row.
* **Data Invariants:** `UUID` PKs across all tables inheriting `BaseEntity` (`id`, `created_at`, `updated_at`, `version`), `NUMERIC(19,2)` currency amounts (`NUMERIC(19,6)` for `exchange_rates`), and `ON DELETE RESTRICT ON UPDATE RESTRICT` foreign keys.

### 3.5. Redis 7 (`redis:7-alpine`)
* **Implementation Status:** Implemented in `docker-compose.yml` (`redis`) and `src/backend/`.
* **Configuration:** `redis:7-alpine`, internal port `6379`, `--appendonly yes --maxmemory-policy noeviction`, persisted to `demo_redis_data`, `2s` Spring Data Redis command/connect timeout.
* **Runtime Responsibilities:**
  1. **JWT Denylist (`TokenBlacklist`):** Stores revoked JWT `jti` keys (`auth:deny:access:{jti}`) until token expiry; `JwtAuthenticationFilter` **fails closed (`503 AUTH_SERVICE_UNAVAILABLE`)** if Redis cannot be reached.
  2. **Atomic AI Daily Rate Limit (`AiRateLimiter`):** Executes atomic Lua `INCR` + `EXPIRE 86400` on `ai:rate:{userId}:{yyyy-MM-dd}` enforcing configurable `AI_DAILY_LIMIT` (default `5`/day in user timezone); **fails closed (`503 AI_RATE_LIMIT_UNAVAILABLE`)** if Redis is unreachable and returns `429 AI_RATE_LIMIT_EXCEEDED` once exhausted.

### 3.6. Receipt & Attachment Metadata Handling
* **Implementation Status:** Relational metadata persistence in `V5` (`transaction_attachments`) via `PersonalTransactionServiceImpl`.
* **Architecture Note:** Earlier PA4 drafts proposed local binary disk storage (`FileSystemReceiptStorage`) or external AWS S3 / Cloudinary buckets. In final `main` (`10a26af`), attachment operations (`POST /api/v1/transactions/{id}/attachments`, `DELETE /api/v1/transactions/{id}/attachments/{attachmentId}`) store validated metadata (`storage_key`, `original_name`, `content_type`, `size_bytes`, `sort_order`) inside PostgreSQL without coupling any cloud storage SDK dependency.

### 3.7. Python FastAPI AI Microservice & LLM Providers (`src/ai-service/`)
* **Implementation Status:** Implemented end-to-end under `src/ai-service/` (service version `0.2.0`) and wired into `docker-compose.yml` (`ai-service`) + Spring Boot (`HttpAiAdvisoryClient`, `AiAdvisoryServiceImpl`).
* **Microservice Stack (`pyproject.toml`, `Dockerfile`):** Python `>=3.10` (`python:3.12-slim`), **FastAPI `>=0.111.0`**, **Uvicorn `[standard]>=0.30.0`**, **Pydantic `>=2.7.0`**, **`httpx >=0.27.0`**, non-root `appuser` (`10001`), listening on port `8001` (`GET /health`, `POST /api/v1/advisory/analyze`).
* **Security & Privacy Boundary (`BR-AI-03`):**
  * Spring Boot authenticates internal requests using header `X-Internal-Token` loaded from `/run/finsync/AI_SERVICE_TOKEN` (generated by `init-secrets`) or `${AI_SERVICE_TOKEN}`.
  * `AiAdvisoryEngine` strips all PII, notes, member names, and UUIDs—converting categories and goals into opaque aliases (`CAT_1`, `GOAL_1`, ...) before sending `AnonymizedPayload`.
* **Provider & Deterministic Fallback (`BR-AI-05`):** Supports **Google Gemini API (`GEMINI_MODEL=gemini-2.5-flash`)** and optional **OpenAI-compatible providers (`FINSYNC_AI_PROVIDER_URL`, `FINSYNC_AI_MODEL=gpt-4o-mini`)** over outbound HTTPS (`httpx`). `HttpAiAdvisoryClient` enforces a `30s` timeout and `1` retry; on provider unavailability, timeout, or schema/income-cap validation failure, `AiAdvisoryServiceImpl` persists deterministic rule-based insights (`source = BASIC`).

---

## 4. Packaging, Orchestration, and Engineering Tooling
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

| Concern | Tool / Standard | Verified Configuration (`main` `10a26af`) |
| :--- | :--- | :--- |
| **Containerization** | Docker & Docker Compose v2 | `docker-compose.yml` orchestrates 5 services (`init-secrets`, `postgres`, `redis`, `backend`, `ai-service`) with volumes `demo_secrets`, `demo_postgres_data`, `demo_redis_data`. |
| **Backend Build** | Apache Maven `3.9.9` | Multi-stage `src/backend/Dockerfile` (`maven:3.9.9-eclipse-temurin-21-alpine` $\rightarrow$ `eclipse-temurin:21-jre-alpine`). |
| **Mobile Build** | Gradle `9.6.0` / AGP `9.4.1` | `src/mobile/gradle/libs.versions.toml` + `app/build.gradle.kts` (`compileSdk 37`, `minSdk 26`). |
| **Admin Web Tooling** | Vite `^7.3.0` / Playwright `^1.58.0` | `npm run build` (`tsc --noEmit && vite build`), `npm run test:e2e` (`src/admin-web/`). |
| **API Documentation** | SpringDoc OpenAPI `3.0.2` | Exposes `/v3/api-docs` and `/swagger-ui.html` via `OpenApiConfig` (`bearerAuth` scheme). |
| **Secrets Management** | `init-secrets` + `.env` | Generates random `DB_PASSWORD`, `JWT_SECRET`, and `AI_SERVICE_TOKEN` under `/run/finsync/*` (`chmod 400`, UID `10001`), plus env vars `GEMINI_API_KEY`, `FINSYNC_BOOTSTRAP_ADMIN_*`. |
| **Spec Kit & Testing** | Spec Kit (`specs/001..003`), JUnit 5, Pytest, Playwright | 24 backend test classes (`mvn test`), Pytest AI service tests, Android JVM/instrumentation tests, and Playwright E2E tests. |

---

## 5. PA4-to-PA5 Synchronization Audit Matrix
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

The matrix below closes every discrepancy tracked in earlier PA4 draft notes against final `main` (`10a26af`):

| Technology | Earlier PA4 Draft Reference | Consolidated PA5 Codebase (`main` `10a26af`) | Resolution Applied |
| :--- | :--- | :--- | :--- |
| **Spring Boot & OpenAPI** | Draft Tech Stack cited `3.3.6` & `2.6.0`; `report.md` B.2 cited `3.3.x`; C.2 cited `4.1.1`. | `pom.xml` pins **Spring Boot `4.1.1`** & **SpringDoc `3.0.2`** with **Nimbus JOSE** (`oauth2-jose`, no JJWT). | Standardized all documentation on **Spring Boot `4.1.1`** & **SpringDoc `3.0.2`**. |
| **Android Mobile** | Draft cited SDK `34`/`35`, Compose `1.6` / BOM `2024.09.00`, Kotlin `1.9.24`, plus `bank/` listener. | `libs.versions.toml` pins **Kotlin `2.2.10`**, **AGP `9.4.1`**, **Compose BOM `2026.02.01`**, **Retrofit `2.11.0`**, **`compileSdk 37`**; `bank/` removed (`b17c7bb`). | Updated mobile stack versions, added `ServerPersonal`/`ServerReportEntry`/`AiAdvisorScreen`, removed `bank/`. |
| **Admin Web Portal** | Draft cited Target React `18`, TailwindCSS `3`, Axios. | **Implemented** (`src/admin-web/`): **React `19.2.0`**, **TypeScript `~5.9.3`**, **Vite `^7.3.0`**, custom `styles.css`, native `fetch`, **Playwright `^1.58.0`**. | Documented as **Implemented** with actual Vite/fetch/Playwright stack. |
| **Redis 7 & Rate Limiting** | Draft Tech Stack marked Redis `Target`. | **Implemented** in `docker-compose.yml` (`redis:7-alpine`), `TokenBlacklist`, and `AiRateLimiter` (Lua quota). | Documented as **Implemented** across JWT revocation & fail-closed AI rate limiting. |
| **Flyway Migrations** | Build 2 covered `V1`–`V3` (`11` tables); old draft cited `V1`–`V7`. | **Implemented** **`V1`–`V10` (`23` relational tables)** including `password_reset_tokens`, personal wallets/txns, budgets/savings, notifications, admin audit logs, `ai_analyses`, and `exchange_rates`. | Updated all schema references to `V1`–`V10` (`23` tables). |
| **AI Microservice & Storage** | AI marked stub (`1.5 Flash` Target); attachments cited `FileSystemReceiptStorage`/AWS S3; auth cited Google OAuth2. | **Implemented** **FastAPI `0.2.0`** (`POST /api/v1/advisory/analyze`) + **Gemini `gemini-2.5-flash`** / OpenAI-compatible + `BASIC` fallback; attachments store DB metadata only; no Google OAuth2 or S3 SDK in `main`. | Updated C4 L1/L2/L3 & Deployment diagrams to match actual boundaries 100%. |
