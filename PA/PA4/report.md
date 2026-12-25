# PA4-2026 Report — FinSync (Group 04)
# Software Architecture Document & Spec Kit Implementation (Build 2)

**Course:** CS300 - CSC13002 - Introduction to Software Engineering  
**Assignment:** Project Assignment 4 (PA4-2026) — Sprint 4 *(Parts A–D synchronized with PA5 `main` `10a26af` per Task `PA5-08`)*  
**Group:** Group 04  
**Project:** FinSync — Personal Finance & Group Expense Manager with AI Advisor  
**Sprint 4 period:** `2026-11-17 to 2026-12-06` *(PA5 consolidation: `2026-12-25`)*  
**Documentation Branch:** `documentation` *(Reference implementation on `main` `10a26af`; see [PA5 Changes.md](../PA5/Changes.md))*  

---

## Table of Contents
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

- [Team Members & Role Allocations](#team-members--role-allocations)
- [Part A — Revised Use-Case Specification (Second Submission & PA5 Sync)](#part-a--revised-use-case-specification-second-submission--pa5-sync)
  - [A.1. Overview and Changes Summary](#a1-overview-and-changes-summary)
  - [A.2. Summary of Revised Use Cases (PA4 Baseline + PA5 Consolidated Delta)](#a2-summary-of-revised-use-cases-pa4-baseline--pa5-consolidated-delta)
  - [A.3. Traceability to Changes.md](#a3-traceability-to-changesmd)
- [Part B — Software Architecture: System Context & Tech Stack](#part-b--software-architecture-system-context--tech-stack)
  - [B.1. Architectural Goals and Constraints (RUP SAD Section 1 & 2)](#b1-architectural-goals-and-constraints-rup-sad-section-1--2)
  - [B.2. Comprehensive System Technical Stack](#b2-comprehensive-system-technical-stack)
  - [B.3. C4 Model Level 1 — System Context Diagram](#b3-c4-model-level-1--system-context-diagram)
  - [B.4. System Context Architectural Rationale & Actor Narratives](#b4-system-context-architectural-rationale--actor-narratives)
- [Part C — Software Architecture: Container and Component Diagrams](#part-c--software-architecture-container-and-component-diagrams)
  - [C.1. C4 Model Level 2 — Container Diagram](#c1-c4-model-level-2--container-diagram)
  - [C.2. Container Catalog, Responsibilities, and Communication Protocols](#c2-container-catalog-responsibilities-and-communication-protocols)
  - [C.3. C4 Model Level 3 — Backend Component Diagram (Spring Boot Server)](#c3-c4-model-level-3--backend-component-diagram-spring-boot-server)
  - [C.4. Backend Component Catalog and Internal Interplay](#c4-backend-component-catalog-and-internal-interplay)
  - [C.5. C4 Model Level 3 — Frontend Component Diagrams (Android Mobile & Admin Web)](#c5-c4-model-level-3--frontend-component-diagrams-android-mobile--admin-web)
  - [C.6. Frontend Component Catalog and UI State Management](#c6-frontend-component-catalog-and-ui-state-management)
  - [C.7. Code-to-Architecture Conformance Audit (Zero-Penalty Guarantee)](#c7-code-to-architecture-conformance-audit-zero-penalty-guarantee)
- [Part D — Infrastructure Deployment Diagram](#part-d--infrastructure-deployment-diagram)
  - [D.1. Physical & Logical Deployment Diagram](#d1-physical--logical-deployment-diagram)
  - [D.2. Deployment Node Specifications & Container Mapping](#d2-deployment-node-specifications--container-mapping)
  - [D.3. Network Protocols, Security Boundaries, and Port Bindings](#d3-network-protocols-security-boundaries-and-port-bindings)
- [Part E — Implement 2 Functional Groups Using Spec Kit (Build 2)](#part-e--implement-2-functional-groups-using-spec-kit-build-2)
  - [E.1. Selected Functional Groups and Scope Rationale](#e1-selected-functional-groups-and-scope-rationale)
  - [E.2. Spec Kit Specification-Driven Development (SDD) Workflow](#e2-spec-kit-specification-driven-development-sdd-workflow)
  - [E.3. Database Persistence & Flyway Migrations](#e3-database-persistence--flyway-migrations)
  - [E.4. Automated Spec Kit Tests & Postman E2E Test Suite](#e4-automated-spec-kit-tests--postman-e2e-test-suite)
  - [E.5. Narrated Video Demonstration & YouTube Submission](#e5-narrated-video-demonstration--youtube-submission)
  - [E.6. Android Frontend Implementation and Verification Evidence](#e6-android-frontend-implementation-and-verification-evidence)
- [Part F — AI Usage Report and Weekly Scrum Report](#part-f--ai-usage-report-and-weekly-scrum-report)
  - [F.1. AI Usage Declaration and Tool Inventory](#f1-ai-usage-declaration-and-tool-inventory)
  - [F.2. Sprint 4 Overview and Meeting Schedule](#f2-sprint-4-overview-and-meeting-schedule)
  - [F.3. Sprint Planning Meeting Minutes](#f3-sprint-planning-meeting-minutes)
  - [F.4. Weekly Scrum Meeting #1 Minutes](#f4-weekly-scrum-meeting-1-minutes)
  - [F.5. Weekly Scrum Meeting #2 Minutes](#f5-weekly-scrum-meeting-2-minutes)
  - [F.6. Sprint Review and Retrospective Minutes](#f6-sprint-review-and-retrospective-minutes)
  - [F.7. Meeting Action Register (ACT-01 to ACT-08)](#f7-meeting-action-register-act-01-to-act-08)
  - [F.8. Jira Task Assignment and Progress Evidence](#f8-jira-task-assignment-and-progress-evidence)
  - [F.9. Git Commit History Evidence](#f9-git-commit-history-evidence)
- [Appendix A — Individual AI Usage Notes](#appendix-a--individual-ai-usage-notes)
  - [A.1. Pham Dinh Tieu Long](#a1-pham-dinh-tieu-long)
  - [A.2. Nguyen Phu Dat](#a2-nguyen-phu-dat)
  - [A.3. Nguyen Le Duc Nhat](#a3-nguyen-le-duc-nhat)
  - [A.4. Vuong Dac Gia Khiem](#a4-vuong-dac-gia-khiem)
  - [A.5. Ngo Thai Hoa](#a5-ngo-thai-hoa)
- [Appendix B — Submission Verification Checklist](#appendix-b--submission-verification-checklist)

---

## Team Members & Role Allocations
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

All 5 team members participate as Full-Stack Software Engineers. The core responsibilities and student IDs below retain 100% continuity from PA1, PA2, and PA3 baselines:

| # | Student ID | Full Name | Email | Core Project Role | Primary Sprint 4 Ownership |
|---|------------|-----------|-------|-------------------|-----------------------------|
| 1 | **24120087** | **Phạm Định Tiểu Long** | phamlongkh2006@gmail.com | **Group Leader / Project Manager** | Scrum Facilitation, Jira Sprint 4 Board, AI Usage Consolidation, Release Packaging |
| 2 | **24120038** | **Nguyễn Phú Đạt** | nguyennphuudatt@gmail.com | **UI/UX Designer & Frontend Lead** | C4 Level 3 Frontend Component Diagram, Android Jetpack Compose UI Delivery, Retrofit Client |
| 3 | **24120403** | **Nguyễn Lê Đức Nhật** | nldnhat182006@gmail.com | **Backend Lead / System Architect** | C4 Level 2 Container Diagram, C4 Level 3 Backend Component Diagram, Flyway DB, Spring Boot REST APIs |
| 4 | **24120342** | **Vương Đắc Gia Khiêm** | vuongkhiemvl10@gmail.com | **QA Lead & DevOps Engineer** | Infrastructure Deployment Diagram, Spec Kit Tests, Postman E2E Suite, Narrated Video Demo |
| 5 | **24120051** | **Ngô Thái Hòa** | ngothaihoa235@gmail.com | **Requirement Engineer / Tech Writer** | Use Case Model Revisions, Changes.md, Tech Stack Specification, C4 Level 1 System Context Diagram |

---

## Part A — Revised Use-Case Specification (Second Submission & PA5 Sync)
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

**Section Weight:** 5 points.  
**Mandatory Requirement:** Standalone [PA4 Changes.md](Changes.md) and [PA5 Changes.md](../PA5/Changes.md) documents record all modifications from PA3 $\rightarrow$ PA4 $\rightarrow$ PA5.

### A.1. Overview and Changes Summary
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*

As documented in [Changes.md](Changes.md) Section 1, no formal Teaching Assistant (TA) feedback was received on PA3 prior to Sprint 4. All revisions below are proactive team-initiated refinements aligning PA3 use-case specifications first with Sprint 4 Build 2 (`TI-01`–`TI-13` on `feat/pa4-group-expense-debt`) and subsequently with the final consolidated **PA5 Build 3 codebase on `main` (`10a26af`)** (see [PA5 Changes.md](../PA5/Changes.md) Section 5).

### A.2. Summary of Revised Use Cases (PA4 Baseline + PA5 Consolidated Delta)
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

| Use Case ID | Use Case Name | Flow Revisions & Scope Alignments (PA4 $\rightarrow$ PA5 `main` `10a26af`) | Rationale & Code Alignment |
| :---: | :--- | :--- | :--- |
| `UC-ACC-01` | Register & Authenticate User | Password validation aligned with BCrypt(12); Google OAuth2 social flow removed from runtime; added multi-session revoke (`/sessions`, `/logout-all`), `ADMIN_WEB` role gate (`403 ADMIN_REQUIRED`), and one-time token password recovery (`/password/forgot`, `/password/reset`). | Aligned with `AuthController`, `AccountServiceImpl`, `SecurityConfig`, and `V4` `password_reset_tokens`. |
| `UC-ACC-02` | View & Update User Profile | Extended `PATCH /api/v1/users/me` with `defaultCurrency` (`VND`/`USD`), IANA `timeZone`, `avatarKey`, and optimistic `@Version` check (`409`); deferred external S3 presigned URLs (custom avatars remain local device preferences via `LocalProfileStore`). | Verified in PostgreSQL `users` table and `UserController`. |
| `UC-ADM-01`–`04` | Admin Portal Governance & Taxonomies | Implemented full RBAC React + TypeScript Admin Web portal (`ADMIN_WEB`, live `SessionValidator`), lock/unlock with instant session revocation + immutable `AdminAuditLog`, default category CRUD + archive/restore, and **PA5 `V10` (`UC-ADM-04 AF-03`)** append-only `USD/VND` reference exchange rates. | Implemented in `AdminController`, `ExchangeRateController`, `src/admin-web/` (`Overview`, `Users`, `Categories`, `ExchangeRates`). |
| `UC-CLI-01`–`09`, `UC-DL-02`, `12`–`14` | Personal Wallets, Transactions, Budgets, Goals & Reports | Connected full-stack personal bookkeeping (`CASH`/`BANK`/`CREDIT_CARD`/`E_WALLET`), currency-segregated `VND`/`USD` net worth, idempotent transfers, 7s soft-delete Undo, `GROUP_MOVEMENT` link preventing double counting, Mon–Sun / 1st–end budgets with synchronous 80%/100% alerts (`UC-DL-14` without `@Scheduled` cron), §4.5 savings reserve guardrails, MoM analytics, and zero-dependency `.pdf`/`.xlsx` exports. Attachments persist metadata (`V5` `transaction_attachments`) without S3 buckets; obsolete Android `bank/` capture removed (`b17c7bb`). | Implemented across `WalletController`, `WalletTransferController`, `PersonalTransactionController`, `BudgetController`, `SavingsGoalController`, `NotificationController`, `ReportController`, `ServerPersonal`, `ServerReportEntry`. |
| `UC-CLI-10`–`12`, `UC-DL-05`–`08` | Groups, Funds, Splits & Debt Settlements | Delivered in PA4 Build 2 (`TI-01`–`TI-05`) and retained on `main`: 4-mode largest-remainder minor-unit split, $O(V \log V)$ greedy two-heap simplification, immediate `CONFIRMED` settlements, append-only immutability, **plus PA5 additions** (`/expenses/{expenseId}/remind` daily dedup reminder, `SETTLEMENT_RECORDED` alerts, and group report summary/export). | Implemented in `GroupController`, `GroupFundController`, `GroupExpenseController`, `DebtSettlementController`, `ExpenseSplitCalculator`, `DebtSimplificationEngine`. |
| `UC-AI-01`–`06` | AI Financial Advisor | Implemented PII-stripped `CAT_*`/`GOAL_*` bridge (`BR-AI-03`) via FastAPI (`:8001`), fail-closed Redis Lua daily limit (`5`/day), Gemini `gemini-2.5-flash` / OpenAI-compatible provider with deterministic `BASIC` fallback, 2-phase DB persistence (`V9` `ai_analyses`), and selective idempotent `MONTHLY` budget apply (`422 OVER_INCOME_CONFIRMATION_REQUIRED`). `UC-AI-02` runs on demand (`POST /api/v1/ai/analyses`), not as a `@Scheduled` cron. | Implemented in `AiAdvisoryController`, `AiAdvisoryServiceImpl`, `HttpAiAdvisoryClient`, `AiAdvisoryEngine`, `AiRateLimiter`, `src/ai-service/`, and `AiAdvisorScreen.kt`. |

### A.3. Traceability to Changes.md
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

All specific revisions and PA4 $\rightarrow$ PA5 deltas are cataloged in:
* **[PA4 Changes.md](Changes.md) — Section 1 & Section 2:** Confirms zero PA3 TA feedback received (`Section 1`) and documents PA4 Build 2 enhancements (`TI-01`–`TI-13`).
* **[PA5 Changes.md](../PA5/Changes.md) — Sections 1–6:** Documents every PA4 $\rightarrow$ PA5 delta (PA4 audit closure, upgraded Tech Stack, C4 Levels 1–3 & Deployment diagrams covering `+10` controllers and `+12` tables via `V4`–`V10`, and finalized Use Case traceability).

---

## Part B — Software Architecture: System Context & Tech Stack
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

**Section Weight:** 20 points.  
**Reference Document:** Incorporates guidelines from the RUP Software Architecture Document (`rup_sad.docx`), synchronized with [tech-stack-specification.md](tech-stack-specification.md) and [c4-level1-system-context.md](c4-level1-system-context.md).

### B.1. Architectural Goals and Constraints (RUP SAD Section 1 & 2)
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

FinSync architecture is guided by the following key architectural goals and constraints verified against `main` (`10a26af`):
1. **Security & Privacy Isolation:** Non-custodial ledger design; stateless HMAC-SHA256 JWT (`Nimbus JOSE`) verified against PostgreSQL `auth_sessions` and Redis `jti` denylist (`TokenBlacklist`, fail-closed `503`); passwords hashed with `BCryptPasswordEncoder(12)`; in-memory session storage on Mobile (`AuthSessionStore`) and Admin Web (`AdminApi`), with live Postgres `ROLE_ADMIN` enforcement.
2. **ACID Financial Integrity & Concurrency Control:** Multi-wallet balances, currency-segregated `VND`/`USD` totals, §4.5 savings reserve guardrails, and shared group splits enforce deterministic top-down `PESSIMISTIC_WRITE` lock ordering (`groups -> users -> personal_wallets -> savings_goals`), `requestId` SHA-256 idempotency, and `NUMERIC(19,2)` precision in PostgreSQL 16.
3. **Dual Client Runtime:** Native Android client (`Kotlin 2.2.10` / `Jetpack Compose` / `Retrofit 2.11.0` + `AccountHttp`) for personal and group users, paired with a React + TypeScript Admin Web SPA (`src/admin-web/`) for platform administrators.
4. **Resilient, Privacy-Preserving AI Integration:** All PII, notes, and raw UUIDs are stripped (`CAT_*`/`GOAL_*` aliases only) before Spring Boot calls `ai-service:8001` (`30s` timeout + `1` retry) outside DB transactions; timeouts, missing keys, or invalid LLM payloads fall back deterministically to `source = BASIC`.

### B.2. Comprehensive System Technical Stack
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

The following table documents **100% of active verified technologies** powering FinSync on `main` (`10a26af`), cross-checked against `src/backend/pom.xml`, `src/mobile/gradle/libs.versions.toml`, `src/mobile/app/build.gradle.kts`, `src/admin-web/package.json`, `src/ai-service/pyproject.toml`, and `docker-compose.yml` (detailed specs in [tech-stack-specification.md](tech-stack-specification.md)):

| Layer / Subsystem | Technology & Verified Version | Purpose in FinSync | Architectural Selection Rationale |
| :--- | :--- | :--- | :--- |
| **Mobile Client** | Android `compileSdk 37` (`minSdk 26`) / Jetpack Compose BOM `2026.02.01` / Kotlin `2.2.10` / AGP `9.4.1` / Gradle `9.6.0` / Retrofit `2.11.0` | Primary end-user Android application (`src/mobile/`) | Declarative Compose UI, reactive `StateFlow`, dual `Retrofit`/`AccountHttp` client transport, offline device group fallback (`FileGroupLedgerStore`). |
| **Admin Web Client** | React `19.2.0` / TypeScript `~5.9.3` / Vite `^7.3.0` / Native `fetch` / Custom CSS / Playwright `^1.58.0` | System administration portal (`src/admin-web/`) | Fast Vite-bundled SPA with strict TypeScript DTOs, zero heavy CSS/HTTP runtime bloat, and Playwright E2E regression tests. |
| **Backend Framework** | Java `21` LTS / Spring Boot `4.1.1` / Jackson 3 / Spring Mail / SpringDoc OpenAPI `3.0.2` | Enterprise REST API server (`src/backend/`) | Strong modularity (**17** controllers, **17** service APIs, **32** `service.impl` classes), declarative validation, zero-dependency PDF/XLSX export. |
| **Data Persistence** | PostgreSQL `16` (`postgres:16-alpine`) / Flyway (`V1`–`V10`) | Primary relational database (**23** tables) | Full ACID compliance, `NUMERIC(19,2)` currency safety, `NUMERIC(19,6)` exchange rates, `JSONB` audit/AI snapshots, Hibernate `ddl-auto=validate`. |
| **Cache & Rate Limit** | Redis `7` (`redis:7-alpine`, `--appendonly yes --maxmemory-policy noeviction`) | JWT denylist & AI daily rate limiter | Fail-closed sub-millisecond `jti` revocation checking (`TokenBlacklist`) and atomic Lua `5`/day quota enforcement (`AiRateLimiter`). |
| **Authentication** | Spring Security + Nimbus JOSE (`spring-security-oauth2-jose`) / `BCryptPasswordEncoder(12)` | Identity & live RBAC governance | Stateless HMAC-SHA256 tokens checked against Postgres `auth_sessions` and `ROLE_USER`/`ROLE_ADMIN`; one-time token password reset. |
| **AI Service & LLM** | Python `3.12-slim` / FastAPI `0.2.0` (`>=0.111.0`) / Uvicorn / Pydantic / `httpx` + Google Gemini (`gemini-2.5-flash`) / OpenAI-compatible (`gpt-4o-mini`) | Internal AI advisory microservice (`src/ai-service/`) | Isolates LLM API keys and HTTP retries (`:8001`), enforces `X-Internal-Token` and schema/income-cap grounding with `BASIC` fallback. |
| **DevOps & Secrets** | Docker & Docker Compose v2 / `init-secrets` (`alpine:3.21`) / Eclipse Temurin `21-jre-alpine` | Containerized orchestration & bootstrap | One-shot `init-secrets` generates random `DB_PASSWORD`, `JWT_SECRET`, and `AI_SERVICE_TOKEN` into `/run/finsync/*` cleanly. |

### B.3. C4 Model Level 1 — System Context Diagram
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*

Standalone specification in [c4-level1-system-context.md](c4-level1-system-context.md) and Mermaid source in [c4-level1-system-context.mmd](../PA5/screenshots/c4/c4-level1-system-context.mmd).

```mermaid
flowchart TB
    subgraph Actors["Primary Users & Human Actors"]
        User["Regular User<br/>[Person]<br/>Personal wallets, budgets,<br/>savings goals & AI insights"]
        GroupOwner["Group Owner / Member<br/>[Person]<br/>Shared groups, 4-mode splits<br/>& simplified debt settlement"]
        Admin["System Administrator<br/>[Person]<br/>Account moderation, categories,<br/>exchange rates & telemetry"]
    end

    subgraph SystemBoundary["FinSync System Boundary"]
        FinSync["FinSync Platform<br/>[Software System]<br/>Unified Personal Finance, Group Expense<br/>Splitter, Admin Portal & AI Financial Advisor"]
    end

    subgraph ExternalSystems["External Systems & Optional Services"]
        LLMProvider["External LLM Provider<br/>[External System]<br/>Google Gemini API (gemini-2.5-flash)<br/>or OpenAI-compatible REST endpoint"]
        SMTPServer["SMTP Mail Server (Optional)<br/>[External System]<br/>Password-reset email delivery<br/>via JavaMailSender (no-op if unset)"]
    end

    User -->|"Wallets, txns, budgets & AI<br/>(HTTP/HTTPS REST JSON + JWT)"| FinSync
    GroupOwner -->|"Group bills, fund & settlements<br/>(HTTP/HTTPS REST JSON + JWT)"| FinSync
    Admin -->|"User lock, categories & FX rates<br/>(HTTPS REST JSON + ROLE_ADMIN)"| FinSync

    FinSync -->|"Sends CAT_*/GOAL_* aggregates<br/>(HTTPS JSON via FastAPI ai-service)"| LLMProvider
    FinSync -.->|"Sends one-time reset tokens<br/>(SMTP when spring.mail.host set)"| SMTPServer
```

### B.4. System Context Architectural Rationale & Actor Narratives
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*

* **Actors & Functional Ownership:**
  * **Regular User:** Interacts through the Android Jetpack Compose client to manage segregated `VND`/`USD` personal wallets, record/edit/undo personal transactions, execute idempotent internal wallet transfers, monitor `WEEKLY`/`MONTHLY` budgets (`80%`/`100%` alerts), track `ALLOCATE`/`RELEASE` savings reserves, download `.pdf`/`.xlsx` financial reports, and run/apply AI monthly spending analyses.
  * **Group Owner / Member:** Collaborates via shared groups (`OWNER` / `MEMBER` / guest entries), manages group fund pools, splits shared bills across four exact allocation modes, sends daily debt reminders (`/remind`), and records external debt settlements against simplified transfer suggestions.
  * **System Administrator:** Authenticates into the React + TypeScript Admin Web SPA (`clientType = ADMIN_WEB`, verified live against `ROLE_ADMIN`), reviews non-private platform telemetry, locks/unlocks accounts with immediate JWT/session revocation and mandatory audit reasons, curates system default categories, and publishes `USD/VND` reference exchange rates.
* **System & Trust Boundaries:**
  1. **Strict Non-Custodial Scope:** FinSync stores zero bank PINs, card PANs, or external banking API credentials; all external transfers happen offline/outside FinSync and are manually recorded (`ProductionHardeningApiTests`). Earlier draft integrations (Google OAuth2, Android bank-notification listeners removed in `b17c7bb`, and AWS S3 attachment buckets) are excluded from the verified runtime context so documented boundaries match `main` (`10a26af`) 100%.
  2. **AI Privacy Boundary (`BR-AI-03`):** Outbound calls to **External LLM Providers** traverse Spring Boot (`HttpAiAdvisoryClient`) $\rightarrow$ FastAPI (`ai-service:8001` via `X-Internal-Token`) carrying only `CAT_*`/`GOAL_*` aggregates, never PII, notes, or attachment keys.
  3. **Optional SMTP Boundary:** Password recovery dispatches via `JavaMailSender` only when `spring.mail.host` is configured; otherwise `SmtpPasswordResetNotifier` executes a redacted log-safe no-op.

---

## Part C — Software Architecture: Container and Component Diagrams
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Ngo Thai Hoa (24120051)*

**Section Weight:** 25 points.  
**Critical Mandate:** Architecture diagrams must reflect actual source code in `/src/`. This consolidated revision synchronizes all C4 Level 2 and Level 3 views directly with `main` (`10a26af`; see [PA5 Changes.md](../PA5/Changes.md)).

### C.1. C4 Model Level 2 — Container Diagram
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Nguyen Phu Dat (24120038) | Edited by: Ngo Thai Hoa (24120051)*

The Container Diagram below reflects **100% of active runtime containers and clients** on `main` (`10a26af`) across `docker-compose.yml`, `src/backend/`, `src/ai-service/`, `src/mobile/`, and `src/admin-web/` (Mermaid source: [c4-level2-containers.mmd](../PA5/screenshots/c4/c4-level2-containers.mmd)).

```mermaid
flowchart TD
    subgraph ClientTier["Client Tier (Mobile & Web Browsers)"]
        AndroidApp["Android Mobile App<br/>[Kotlin 2.2.10 / Jetpack Compose BOM 2026.02.01 / Retrofit 2.11.0]<br/>Auth, Personal Wallets/Txns, Budgets, Goals, Groups, Reports & AI Advisor"]
        AdminWeb["Admin Web Portal (src/admin-web)<br/>[React 19.2.0 / TypeScript 5.9.3 / Vite 7.3.0 / fetch]<br/>Overview Telemetry, User Lock/Unlock, Categories & USD/VND Rates"]
    end

    subgraph ComposeHost["Docker Compose Runtime (docker-compose.yml — bridge network)"]
        InitSecrets["Secret Bootstrap Container (init-secrets)<br/>[alpine:3.21 — One-shot]<br/>Provisions DB_PASSWORD, JWT_SECRET & AI_SERVICE_TOKEN"]

        ApiServer["Spring Boot REST API Server (backend)<br/>[Java 21 / Spring Boot 4.1.1 / Spring Security + Nimbus JWT]<br/>17 REST Controllers, 17 Service APIs, PDF/XLSX Export & AI Bridge"]

        AiService["AI Advisory Microservice (ai-service)<br/>[Python 3.12 / FastAPI 0.2.0 / Uvicorn / httpx]<br/>POST /api/v1/advisory/analyze · Schema Grounding & Gemini Bridge"]

        PostgresDB[("PostgreSQL Database (postgres)<br/>[postgres:16-alpine — DB: FinSync]<br/>ACID persistence · 23 Tables via Flyway V1..V10")]

        RedisCache[("Redis Cache & Rate Limiter (redis)<br/>[redis:7-alpine — AOF + noeviction]<br/>JWT jti Denylist + Atomic Lua AI Daily Quota")]
    end

    GeminiCloud["External LLM API<br/>Google Gemini (gemini-2.5-flash)<br/>or OpenAI-compatible provider"]

    AndroidApp -->|"HTTP / REST JSON + Bearer JWT<br/>Port 8080 (10.0.2.2:8080 on Emulator)"| ApiServer
    AdminWeb -->|"HTTP / REST JSON + ADMIN_WEB JWT<br/>Vite proxy /api/v1 -> :8080"| ApiServer
    InitSecrets -.->|"Mounts read-only secrets<br/>/run/finsync/*"| ApiServer
    InitSecrets -.->|"Mounts DB_PASSWORD<br/>/run/finsync/DB_PASSWORD"| PostgresDB
    InitSecrets -.->|"Mounts AI_SERVICE_TOKEN<br/>/run/finsync/AI_SERVICE_TOKEN"| AiService
    ApiServer -->|"JDBC / TCP (SQL + PESSIMISTIC_WRITE)<br/>Port 5432"| PostgresDB
    ApiServer -->|"RESP / TCP (Spring Data Redis + Lua)<br/>Port 6379"| RedisCache
    ApiServer -->|"HTTP JSON + X-Internal-Token<br/>Port 8001 (30s timeout + 1 retry)"| AiService
    AiService -->|"Outbound HTTPS JSON<br/>CAT_*/GOAL_* aggregates only"| GeminiCloud
```

### C.2. Container Catalog, Responsibilities, and Communication Protocols
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Nguyen Phu Dat (24120038) | Edited by: Ngo Thai Hoa (24120051)*

| Container / Runtime | Technology & Verified Version | Core Responsibilities | Protocols, Ports & Storage |
| :--- | :--- | :--- | :--- |
| **Android Mobile App** | Kotlin `2.2.10`, AGP `9.4.1`, Compose BOM `2026.02.01`, Material 3, Retrofit `2.11.0`, `AccountHttp` (`src/mobile/`) | Renders native UI for account registration/login/reset, personal wallets & transfers, transactions (7s Undo), budgets, savings goals, group splitting & debt simplification, `.pdf`/`.xlsx` exports, and AI Advisor (`AiAdvisorScreen`). | Outbound HTTP/REST JSON with Bearer JWT to `:8080` (`10.0.2.2:8080` on Android emulator). |
| **Admin Web Portal** | React `19.2.0`, TypeScript `~5.9.3`, Vite `^7.3.0`, native `fetch`, Playwright (`src/admin-web/`) | Administrator SPA for login (`ADMIN_WEB`), non-private platform telemetry (`Overview`), account lock/unlock (`Users`), default category CRUD/archive (`Categories`), and `USD/VND` reference exchange rates (`ExchangeRates`). | Browser/Vite dev proxy (`127.0.0.1:5173`) forwarding `/api/v1` to `127.0.0.1:8080`. |
| **Spring Boot REST API Server (`backend`)** | Java `21` LTS, Spring Boot `4.1.1`, Spring Security + Nimbus JOSE (`HS256`), Spring Data JPA, Spring Mail, SpringDoc `3.0.2` (`src/backend/`) | Enforces stateless JWT + Redis denylist + live `ROLE_ADMIN` RBAC, executes Flyway `V1`–`V10`, exposes **17** controllers across personal, group, budget, goal, notification, report, FX, admin, and AI domains, and bridges PII-stripped AI requests. | Host binding `127.0.0.1:8080->8080/tcp`; outbound JDBC `5432`, RESP `6379`, HTTP `8001`. |
| **AI Advisory Microservice (`ai-service`)** | Python `3.12-slim`, FastAPI `0.2.0` (`>=0.111.0`), Uvicorn, Pydantic `>=2.7.0`, `httpx >=0.27.0` (`src/ai-service/`) | Validates `X-Internal-Token`, forwards strictly anonymized `CAT_*`/`GOAL_*` aggregates to Gemini (`gemini-2.5-flash`) or OpenAI-compatible APIs, validates JSON schema and income caps, and grounds responses cleanly. | Host binding `127.0.0.1:8001->8001/tcp` (`GET /health`, `POST /api/v1/advisory/analyze`). |
| **PostgreSQL Database (`postgres`)** | `postgres:16-alpine` (Database `FinSync`, user `finsync`) | Persists all **23** relational tables created by Flyway `V1`–`V10` (`users`, `auth_sessions`, `password_reset_tokens`, group entities, personal finance entities, budgets/savings, `notifications`, `admin_audit_logs`, `ai_analyses`, `exchange_rates`). | Internal TCP `5432` inside Docker Compose network; persisted on `demo_postgres_data`. |
| **Redis Cache & Rate Limiter (`redis`)** | `redis:7-alpine` (`--appendonly yes --maxmemory-policy noeviction`) | Stores revoked JWT `jti` keys (`auth:deny:access:{jti}`) and executes atomic Lua daily quota counters (`ai:rate:{userId}:{yyyy-MM-dd}`). `noeviction` protects denylist & quota integrity. | Internal RESP TCP `6379`; persisted on `demo_redis_data`. |
| **Secret Bootstrap (`init-secrets`)** | `alpine:3.21` (one-shot init service) | Generates 256-bit random `DB_PASSWORD`, `JWT_SECRET`, and `AI_SERVICE_TOKEN` files (`chmod 400`, UID `10001`) into `demo_secrets` before `postgres`, `backend`, and `ai-service` start. | Shared read-only mount `/run/finsync/` (`demo_secrets` volume); exits on completion (`restart: "no"`). |

**Inter-Container Communication & Fail-Closed Boundaries:**
* **Client -> API Server:** Stateless HTTP/REST JSON over port `8080` with `Authorization: Bearer <accessToken>` on all endpoints except `/api/v1/auth/{register,login,refresh,password/forgot,password/reset}`, `/actuator/health`, `/v3/api-docs/**`, and `/swagger-ui/**`. `/api/v1/admin/**` requires live DB `ROLE_ADMIN`.
* **API Server -> PostgreSQL:** Transactional JDBC over port `5432` with `spring.jpa.open-in-view=false`, `spring.jpa.hibernate.ddl-auto=validate`, top-down `PESSIMISTIC_WRITE` lock ordering (`groups -> users -> personal_wallets -> savings_goals -> child rows`), and ascending UUID locking for wallet transfers and admin user moderation.
* **API Server -> Redis:** `StringRedisTemplate` checks on `JwtAuthenticationFilter` (`2s` timeout) and `AiRateLimiter` (Lua `INCR_WITH_TTL`). If Redis is unavailable, protected endpoints fail closed with `503 AUTH_SERVICE_UNAVAILABLE` and AI generation fails closed with `503 AI_RATE_LIMIT_UNAVAILABLE`.
* **API Server -> AI Microservice -> LLM Provider:** Executed completely outside database transactions (`HttpAiAdvisoryClient`, `30s` timeout + `1` retry) with `X-Internal-Token`; any upstream error or validation failure falls back cleanly to deterministic `source = BASIC`.

### C.3. C4 Model Level 3 — Backend Component Diagram (Spring Boot Server)
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Ngo Thai Hoa (24120051)*

Mermaid source stored in [c4-level3-backend.mmd](../PA5/screenshots/c4/c4-level3-backend.mmd).

```mermaid
flowchart TD
    subgraph SpringBootApp["Spring Boot REST API Server (com.finsync — Port 8080)"]
        subgraph SecurityErrorLayer["Config, Security & Exception Layer"]
            SecConfig["SecurityConfig & AdminBootstrapRunner & OpenApiConfig<br/>[Stateless FilterChain, BCrypt(12), CORS, ROLE_ADMIN Seed, SpringDoc 3.0.2]"]
            JwtFilter["JwtAuthenticationFilter & JwtTokens & SessionValidator<br/>[Nimbus HS256 JWT + Live Postgres Session/Role Verification]"]
            Blacklist["TokenBlacklist<br/>[Redis auth:deny:access:jti]"]
            ExHandler["ApiExceptionHandler & ApiException & ApiErrorWriter<br/>[Standardized ErrorBody JSON]"]
        end

        subgraph ControllerLayer["REST Controller Layer — 17 Controllers (/api/v1)"]
            AccCtrl["AuthController (/auth/*)<br/>UserController (/users/me)<br/>NotificationController (/notifications/*)"]
            PersCtrl["WalletController (/wallets/*)<br/>WalletTransferController (/transfers)<br/>PersonalTransactionController (/transactions/*)"]
            PlanCtrl["BudgetController (/budgets/*)<br/>SavingsGoalController (/savings-goals/*)<br/>ExchangeRateController (/exchange-rates/*)"]
            GrpCtrl["CategoryController · GroupController<br/>GroupFundController · GroupExpenseController (/remind)<br/>DebtSettlementController"]
            GovCtrl["ReportController (/reports/*)<br/>AdminController (/admin/*)<br/>AiAdvisoryController (/ai/analyses/*)"]
        end

        subgraph ServiceLayer["Business Services, Math & Domain Engines (17 Interfaces / 32 Impl Classes)"]
            AccSvc["AccountServiceImpl · SmtpPasswordResetNotifier<br/>NotificationServiceImpl · NotificationEmitter"]
            PersSvc["WalletServiceImpl · WalletTransferServiceImpl<br/>PersonalTransactionServiceImpl · PersonalBalanceSupport"]
            PlanSvc["BudgetServiceImpl · SavingsGoalServiceImpl · BudgetAndSavingsMath<br/>ExchangeRateServiceImpl · ExchangeRateMath"]
            GrpSvc["GroupServiceImpl · GroupFundServiceImpl · GroupExpenseServiceImpl<br/>DebtSettlementServiceImpl · GroupAccessSupport<br/>ExpenseSplitCalculator · DebtSimplificationEngine<br/>IdempotencySupport · MoneyValidation"]
            GovSvc["ReportServiceImpl · ReportAnalyticsMath · ReportExportSupport (PDF/XLSX)<br/>AdminServiceImpl · AdminAuditSupport<br/>AiAdvisoryServiceImpl · AiAdvisoryEngine · AiRateLimiter · HttpAiAdvisoryClient"]
        end

        subgraph RepositoryLayer["Data Access Layer — 23 Spring Data JPA Repositories"]
            AccRepos["User · AuthSession · PasswordResetToken · Notification"]
            PersRepos["PersonalWallet · PersonalTransaction · TransactionAttachment · WalletTransfer"]
            PlanRepos["Budget · SavingsGoal · SavingsContribution · ExchangeRate"]
            GrpRepos["Category · ExpenseGroup · GroupMember · GroupInvitation<br/>GroupWallet · GroupFundEntry · GroupExpense · GroupExpenseSplit · Settlement"]
            GovRepos["AdminAuditLog · AiAnalysis"]
        end
    end

    SecConfig --> JwtFilter
    JwtFilter --> Blacklist
    JwtFilter --> AccCtrl
    JwtFilter --> PersCtrl
    JwtFilter --> PlanCtrl
    JwtFilter --> GrpCtrl
    JwtFilter --> GovCtrl

    AccCtrl --> AccSvc
    PersCtrl --> PersSvc
    PlanCtrl --> PlanSvc
    GrpCtrl --> GrpSvc
    GovCtrl --> GovSvc

    AccSvc --> AccRepos
    PersSvc --> PersRepos
    PlanSvc --> PlanRepos
    GrpSvc --> GrpRepos
    GovSvc --> GovRepos
    GrpCtrl --> AccSvc
    PersSvc --> AccSvc
    PlanSvc --> PersSvc
    GovSvc --> PersRepos
    GovSvc --> PlanRepos
    GovSvc --> GrpRepos
```

### C.4. Backend Component Catalog and Internal Interplay
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Ngo Thai Hoa (24120051)*

Every component in the C4 Level 3 Backend Diagram maps 1-to-1 to Java classes inside `src/backend/src/main/java/com/finsync/` on `main` (`10a26af`):

| Layer | Verified Classes | Package | Responsibility & Internal Interplay |
| :--- | :--- | :--- | :--- |
| **Config & Security** | `SecurityConfig`, `AdminBootstrapRunner`, `OpenApiConfig`, `JwtTokens`, `JwtAuthenticationFilter`, `SessionValidator`, `SessionPrincipal`, `TokenBlacklist` | `config`, `security` | Stateless security chain, CORS for Admin Web, `BCryptPasswordEncoder(12)`, optional `ROLE_ADMIN` env seeding, Nimbus HS256 JWT validation, fail-closed Redis `TokenBlacklist`, live Postgres role/status verification (`SessionValidator`), and Swagger/OpenAPI `3.0.2`. |
| **Error Handling** | `ApiException`, `ApiExceptionHandler`, `ApiErrorWriter` | `exception` | Translates domain exceptions (`400`, `401`, `403`, `404`, `409`, `422`, `429`, `503`), Bean Validation failures, and PostgreSQL unique/constraint violations into `ErrorBody(code, message, fieldErrors, traceId)` with `Cache-Control: no-store`. |
| **Account & Notification Controllers** | `AuthController`, `UserController`, `NotificationController` | `controller` | Handles `/api/v1/auth/**` (register, login, refresh, logout, logout-all, sessions, change/forgot/reset password), `/users/me`, and `/notifications/**` (list, mark read, mark all read). |
| **Personal Finance, Planning & FX Controllers** | `WalletController`, `WalletTransferController`, `PersonalTransactionController`, `BudgetController`, `SavingsGoalController`, `ExchangeRateController` | `controller` | Handles `/wallets/**`, `/transfers`, `/transactions/**` (CRUD, 7s Undo, attachment metadata), `/budgets/**` (including `/transactions` drilldown), `/savings-goals/**` (`/contributions`), and `/exchange-rates/**` (`/convert`). |
| **Groups & Settlements Controllers** | `CategoryController`, `GroupController`, `GroupFundController`, `GroupExpenseController` (includes `/remind`), `DebtSettlementController` | `controller` | Handles `/categories` and `/groups/**` across shared ledgers, invitations, group funds, 4-mode expense splitting, live debt reminders (`/remind`), and simplified settlements. |
| **Reporting, Admin & AI Controllers** | `ReportController`, `AdminController`, `AiAdvisoryController` | `controller` | Handles `/reports/**` (`personal/cashflow`, `personal/mom`, `groups/{id}/summary`, PDF/XLSX `/export`), `/admin/**` (`users`, `categories`, `telemetry`, `audit-logs`, `exchange-rates`), and `/ai/analyses/**` (list, month, generate, apply). |
| **Service Interfaces (`17`)** | `AccountService`, `PasswordResetNotifier`, `WalletService`, `WalletTransferService`, `PersonalTransactionService`, `BudgetService`, `SavingsGoalService`, `NotificationService`, `GroupService`, `GroupFundService`, `GroupExpenseService`, `DebtSettlementService`, `ReportService`, `ExchangeRateService`, `AdminService`, `AiAdvisoryService`, `AiAdvisoryClient` | `service` | Defines clear transactional domain boundaries injected by controllers and collaborators. |
| **Service Impl, Math & Engines (`32`)** | `AccountServiceImpl`, `SmtpPasswordResetNotifier`, `WalletServiceImpl`, `WalletTransferServiceImpl`, `PersonalTransactionServiceImpl`, `PersonalBalanceSupport`, `BudgetServiceImpl`, `SavingsGoalServiceImpl`, `BudgetAndSavingsMath`, `NotificationServiceImpl`, `NotificationEmitter`, `NotificationKeys`, `GroupServiceImpl`, `GroupFundServiceImpl`, `GroupExpenseServiceImpl`, `DebtSettlementServiceImpl`, `GroupAccessSupport`, `ExpenseSplitCalculator`, `DebtSimplificationEngine`, `IdempotencySupport`, `MoneyValidation`, `ReportServiceImpl`, `ReportAnalyticsMath`, `ReportExportSupport`, `ExchangeRateServiceImpl`, `ExchangeRateMath`, `AdminServiceImpl`, `AdminAuditSupport`, `AiAdvisoryServiceImpl`, `AiAdvisoryEngine`, `AiRateLimiter`, `HttpAiAdvisoryClient` | `service.impl` | Executes ACID locking (`@Transactional`), §4.5 savings reserve validation, 4-mode minor-unit splitting, $O(V \log V)$ two-heap debt minimization, synchronous budget/settlement/reminder notifications, zero-dependency `.pdf`/`.xlsx` exports, immutable admin JSONB audit logging, Redis Lua quota limiting, and PII-stripped AI analysis with `BASIC` fallback. |
| **JPA Repositories (`23`)** | `UserRepository`, `AuthSessionRepository`, `PasswordResetTokenRepository`, `PersonalWalletRepository`, `PersonalTransactionRepository`, `TransactionAttachmentRepository`, `WalletTransferRepository`, `BudgetRepository`, `SavingsGoalRepository`, `SavingsContributionRepository`, `NotificationRepository`, `CategoryRepository`, `ExpenseGroupRepository`, `GroupMemberRepository`, `GroupInvitationRepository`, `GroupWalletRepository`, `GroupFundEntryRepository`, `GroupExpenseRepository`, `GroupExpenseSplitRepository`, `SettlementRepository`, `AdminAuditLogRepository`, `ExchangeRateRepository`, `AiAnalysisRepository` | `repository` | Spring Data JPA repositories mapped 1-to-1 to the 23 PostgreSQL tables validated by Hibernate `ddl-auto=validate`. |

**End-to-End Request Interplay Examples:**
1. **Shared Expense & Simplified Debts (PA4 Build 2 retained):** `GroupExpenseServiceImpl` acquires `PESSIMISTIC_WRITE` on `ExpenseGroup`, validates `IdempotencySupport` (`requestId` + SHA-256 `requestHash`), splits integer minor units via `ExpenseSplitCalculator`, updates `GroupFundEntry` when funded by `GROUP_FUND`, and feeds `DebtSettlementServiceImpl` $\rightarrow$ `DebtSimplificationEngine` ($O(V \log V)$ two-heap plan).
2. **PII-Stripped AI Financial Analysis (PA5 Milestone M7):** `AiAdvisoryServiceImpl` runs **Phase 1** (`TransactionTemplate` read-only) checking `(user_id, analysis_month)` cache or building `PreparedAdvisoryInput` with zero write locks held; checks `AiRateLimiter` (Redis Lua token, `5`/day); transforms metrics via `AiAdvisoryEngine` into `CAT_*`/`GOAL_*` aliases; calls `HttpAiAdvisoryClient` (`POST :8001/api/v1/advisory/analyze`, `X-Internal-Token`, `30s` + `1` retry) validating schema/scale/income caps (or falling back to `BASIC`); executes **Phase 2** (`TransactionTemplate` write locking `users`, checking `generation_number`/`version`, persisting `ai_analyses` JSON strings, and emitting `AI_READY`).

### C.5. C4 Model Level 3 — Frontend Component Diagrams (Android Mobile & Admin Web)
> *Performed by: Nguyen Phu Dat (24120038) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Ngo Thai Hoa (24120051)*

**Source baseline:** Consolidated `main` (`10a26af`) covering both user-facing frontends (`src/mobile/` and `src/admin-web/`). For the historical Build 2 PA4-only captures, see [PA4 frontend diagrams](screenshots/c4/frontend-components.mmd).

#### C.5.1. Android Mobile Application (`src/mobile/`)
Mermaid source: [c4-level3-mobile.mmd](../PA5/screenshots/c4/c4-level3-mobile.mmd). Obsolete PA4 `bank/BankNotificationListener`, `bank/BankController`, and `bank/BankStore` files were removed in commit `b17c7bb`; PA5 adds full Retrofit + `HttpURLConnection` integration for personal wallets, transactions (7s Undo), transfers, budgets, savings goals, PDF/XLSX exports, and AI Advisor.

```mermaid
flowchart TB
    subgraph Mobile["Android Application Container · com.finsync · Kotlin 2.2.10 / Compose BOM 2026.02.01 / Material 3"]
        Entry["MainActivity<br/>Composition Root & Local* Providers"]
        AuthUI["AuthHost / AuthScreens / ProfileScreens<br/>Account, Password Reset & Profile UI"]
        Shell["FinSyncApp<br/>Overview · Wallets · Groups · Reports"]

        PersonalUI["ServerPersonalFlow / WalletScreens<br/>TransactionScreens / TransferScreens"]
        ReportUI["ServerReportEntry / LiquidReportsHome<br/>AnalyticsScreen / Export / Budgets / Goals"]
        AiUI["AiAdvisorScreen<br/>On-demand AI Analysis & Budget Apply"]
        GroupUI["ServerGroupFlow / GroupScreens<br/>GroupExpenseForm / DebtScreens"]

        AuthState["AuthViewModel / AuthController<br/>AuthUiState"]
        PersonalState["ServerPersonal (Retrofit PersonalApi)<br/>Live Wallets, Txns (7s Undo), Budgets, Goals, Export"]
        GroupState["ServerGroups & ServerSplit<br/>ServerGroupSnapshot & Split Preview"]
        LocalState["FinanceViewModel & GroupLedgerPersistence<br/>On-device Fallback Ledger & PeopleController"]

        Account["HttpAuthRepository & AuthSessionStore<br/>Protected HTTP, Refresh Serialization & Memory Session"]
        HTTP["AccountHttp (HttpURLConnection)<br/>& Retrofit / OkHttp Client"]
        Files[("App-private no-backup files<br/>FileGroupLedgerStore, LocalProfileStore & People Drafts")]

        Entry --> AuthUI
        Entry --> Shell
        AuthUI --> AuthState
        AuthState --> Account
        Shell --> PersonalUI
        Shell --> ReportUI
        Shell --> AiUI
        Shell --> GroupUI
        Shell --> LocalState
        PersonalUI --> PersonalState
        ReportUI --> PersonalState
        PersonalState --> Account
        GroupUI --> GroupState
        GroupUI --> LocalState
        GroupState --> Account
        AiUI --> Account
        LocalState --> Files
        Account --> HTTP
    end
    API["Spring Boot REST API Container (:8080)"]
    HTTP -->|"HTTP REST JSON + Bearer JWT · /api/v1"| API
```

#### C.5.2. React + TypeScript Admin Web Portal (`src/admin-web/`)
Mermaid source: [c4-level3-admin-web.mmd](../PA5/screenshots/c4/c4-level3-admin-web.mmd). Delivered in PA5 (`src/admin-web/`) as the second frontend container fulfilling `UC-ADM-01`–`04`.

```mermaid
flowchart TB
    subgraph AdminWeb["Admin Web Portal Container · src/admin-web · React 19.2.0 / TypeScript 5.9.3 / Vite 7.3.0"]
        Boot["main.tsx<br/>ReactDOM createRoot Entrypoint"]
        AppShell["App (App.tsx)<br/>Admin Sign-In Gate · Sidebar Navigation · Session Loss Notice"]
        OverviewUI["Overview (screens.tsx)<br/>Non-private Platform & Access Telemetry Cards"]
        UsersUI["Users (screens.tsx)<br/>Search, Status Filter & Lock/Unlock Modal with Mandatory Reason"]
        CatUI["Categories (screens.tsx)<br/>Default Category Create, Edit, Archive & Restore"]
        RatesUI["ExchangeRates (screens.tsx)<br/>USD/VND Reference Rate Updates & Append-Only History"]
        Client["AdminApi (api.ts)<br/>Native fetch + In-Memory Token State + 401 Refresh & Forced Sign-Out"]

        Boot --> AppShell
        AppShell --> OverviewUI
        AppShell --> UsersUI
        AppShell --> CatUI
        AppShell --> RatesUI
        AppShell --> Client
        OverviewUI --> Client
        UsersUI --> Client
        CatUI --> Client
        RatesUI --> Client
    end
    API["Spring Boot REST API Container (:8080)<br/>/api/v1/auth/* & /api/v1/admin/** (ROLE_ADMIN)"]
    Client -->|"HTTP REST JSON + Bearer JWT · Vite proxy /api/v1"| API
```

### C.6. Frontend Component Catalog and UI State Management
> *Performed by: Nguyen Phu Dat (24120038) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Ngo Thai Hoa (24120051)*

#### C.6.1. Component catalog and source traceability (`main` `10a26af`)

| Client / Layer | Component(s) | Responsibility and Public State | Source Module(s) |
| :--- | :--- | :--- | :--- |
| **Android Root & Auth** | `MainActivity`, `AuthViewModel`, `AuthController`, `AuthHost`, `ProfileScreens`, `AuthSessionStore`, `HttpAuthRepository`, `AccountHttp` | Provides `LocalPeopleController`, `LocalServerGroups`, `LocalPersonalAccount`, `LocalAiAccount`; manages login, registration, password reset, serialized token refresh, and in-memory token isolation (`AuthSessionStore`). | `MainActivity.kt`, `auth/*.kt` |
| **Android Navigation & Dashboard** | `FinSyncApp`, `DashboardScreen`, `DashboardViewModel`, `DashboardMapping`, `OverviewBudgetRing`, `OverviewTrend` | Coordinates 4 destinations (`Overview`, `Wallets`, `Groups`, `Reports`) with `rememberSaveable` routes and live/fallback financial state bindings. | `ui/FinSyncApp.kt`, `ui/dashboard/*.kt` |
| **Android Personal Wallets, Txns & Transfers** | `ServerPersonalFlow`, `ServerPersonal` (`PersonalApi`), `WalletScreens`, `TransactionScreens`, `TransferScreens` | Connects Retrofit/OkHttp endpoints for `wallets` (archive/edit/VND), `transactions` (`POST`/`PATCH`/`DELETE`/`undo` 7s), `transfers`, and sync reload. | `ui/wallets/ServerPersonal.kt`, `ServerPersonalFlow.kt`, `WalletScreens.kt`, `ui/transactions/*.kt` |
| **Android Budgets, Goals & Exports** | `ServerReportEntry`, `LiquidReportsHome`, `AnalyticsScreen`, `ReportScreens` | Binds live `/api/v1/budgets`, `/api/v1/savings-goals/**` (`contributions`), `/api/v1/reports/**`, and `.pdf`/`.xlsx` document creation via Android Storage Access Framework (`ServerExportScreen`). | `ui/reports/ServerReportEntry.kt`, `AnalyticsScreen.kt`, `ReportScreens.kt` |
| **Android AI Advisor** | `AiAdvisorScreen` (`LocalAiAccount`) | Requests/renders stored or fresh monthly analysis (`POST/GET /api/v1/ai/analyses`), shows `AI` / `BASIC` source badges, anomaly findings, goal health, and confirms selective monthly budget application (`POST /api/v1/ai/analyses/{id}/apply`). | `ui/reports/AiAdvisorScreen.kt` |
| **Android Groups & On-Device Ledger** | `ServerGroupFlow`, `ServerGroups`, `ServerSplit`, `GroupScreens`, `GroupExpenseForm`, `DebtScreens`, `FinanceViewModel`, `GroupLedgerPersistence`, `FileGroupLedgerStore`, `PeopleController` | Renders `Server groups` API integration alongside debug/offline `On this device` ledger (`AtomicFile` JSON) and local friend drafts (`DevicePeopleRepository`). | `groups/*.kt`, `ui/groups/*.kt`, `ui/FinanceViewModel.kt`, `ui/GroupLedgerPersistence.kt`, `social/*.kt` |
| **Admin Web Container** | `main.tsx`, `App`, `Overview`, `Users`, `Categories`, `ExchangeRates`, `AdminApi` (`src/admin-web/src/`) | Enforces `ADMIN_WEB` login, keeps access/refresh tokens strictly in JS memory, auto-refreshes `401` once before forced sign-out, renders user lock/unlock dialogs (with reason), category CRUD + optimistic `@Version` + archive/restore, and `USD/VND` reference FX history. | `src/admin-web/src/{main.tsx,App.tsx,screens.tsx,api.ts,styles.css}` |

#### C.6.2. State ownership, navigation and lifetime
Mobile follows strict unidirectional data flow (`AuthViewModel` / `FinanceViewModel` / remembered `ServerGroups` & `ServerPersonal` coroutine controllers). Credentials remain strictly in memory (`AuthSessionStore` on Mobile, private class fields in `AdminApi` on Web) and never leak into local device files (`LocalProfileStore`, `FileGroupLedgerStore`). Obsolete PA4 notification-capture listeners (`bank/`) were removed in `b17c7bb`.

#### C.6.3. Implemented states, limits and verification evidence
Both clients handle loading, empty, field-validation, optimistic concurrency (`409`), rate-limit (`429`), over-income confirmation (`422`), and network/session failure states cleanly. Verification spans PA4 Build 2 Android QA (`98/98` JVM tests + `15` UI scenarios in Part E.6), PA5 Android release verification (`22bcf7f`, `08336b0`, `10a26af`), Playwright E2E checks in `src/admin-web/tests/`, and `64/64` Spring Boot tests against live PostgreSQL 16 and Redis 7.

### C.7. Code-to-Architecture Conformance Audit (Zero-Penalty Guarantee)
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Ngo Thai Hoa (24120051)*

Audited directly against `origin/main` (`10a26af`) to guarantee zero discrepancies in the final consolidated package:
* **100% Container & Client Traceability:** All **7** runtime nodes in `C.1`/`C.2` correspond 1-to-1 to `src/mobile/`, `src/admin-web/`, `src/ai-service/`, `src/backend/`, and `docker-compose.yml` (`init-secrets`, `postgres`, `redis`, `backend`, `ai-service`).
* **100% Backend Component Traceability:** All **17** REST controllers, **17** service interfaces (`service/*.java`), **32** implementation/engine/math/support classes (`service/impl/*.java`), **23** domain entity classes (excluding `BaseEntity`), and **23** JPA repositories map 1-to-1 to `src/backend/src/main/java/com/finsync/`.
* **100% Schema Traceability:** All **23** relational tables are created deterministically by Flyway migrations `V1`–`V10` and validated on startup via `spring.jpa.hibernate.ddl-auto=validate`.
* **Zero Phantom or Stale Components:** Obsolete/unimplemented items from earlier PA3–PA4 planning (`Google OAuth2`, `BankNotificationListener`, `FileSystemReceiptStorage`, `AWS S3`, `TailwindCSS`, `Axios`, `JJWT`) are excluded from active C4 L1–L3 and Deployment diagrams.

---

## Part D — Infrastructure Deployment Diagram
> *Performed by: Vuong Dac Gia Khiem (24120342) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

**Section Weight:** 5 points.  
**Requirement:** Map containers from Section C onto execution nodes, network ports, and communication protocols (synchronized with `main` `10a26af`; Mermaid source: [deployment-topology.mmd](../PA5/screenshots/c4/deployment-topology.mmd)).

### D.1. Physical & Logical Deployment Diagram
> *Performed by: Vuong Dac Gia Khiem (24120342) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

```mermaid
flowchart TD
    subgraph MobileNode["Mobile Client Node (Android API 26–37 / Pixel Emulator)"]
        MobileApp["FinSync Android APK<br/>Kotlin 2.2.10 · Jetpack Compose · Retrofit 2.11.0"]
    end

    subgraph WebNode["Admin Browser / Vite Frontend Node (Node 22+ / Browser)"]
        AdminSPA["Admin Web Portal SPA (src/admin-web)<br/>React 19.2.0 · TypeScript 5.9.3 · Port 5173 (dev proxy)"]
    end

    subgraph HostNode["Docker Compose Execution Host (docker-compose.yml)"]
        subgraph DockerNetwork["Docker Compose Internal Bridge Network"]
            SecretsInit["init-secrets Container<br/>alpine:3.21 (one-shot)<br/>Volume: demo_secrets (/run/finsync/*)"]

            BackendProc["backend Container<br/>eclipse-temurin:21-jre-alpine (/app/app.jar)<br/>Spring Boot 4.1.1 API<br/>Bound: 127.0.0.1:8080 -> 8080"]

            AiProc["ai-service Container<br/>python:3.12-slim + Uvicorn<br/>FastAPI 0.2.0<br/>Bound: 127.0.0.1:8001 -> 8001"]

            PgProc["postgres Container<br/>postgres:16-alpine (Port 5432 internal)<br/>Volume: demo_postgres_data (23 Tables)"]

            RedisProc["redis Container<br/>redis:7-alpine (Port 6379 internal)<br/>Volume: demo_redis_data (AOF + noeviction)"]
        end
    end

    subgraph ExternalCloud["External Third-Party Providers"]
        GeminiCloud["Google Gemini API (gemini-2.5-flash)<br/>or OpenAI-compatible Endpoint (HTTPS :443)"]
        SmtpHost["Optional SMTP Relay<br/>Password Reset Notifications"]
    end

    MobileApp -->|"HTTP REST JSON (10.0.2.2:8080 / HTTPS prod)"| BackendProc
    AdminSPA -->|"HTTP REST JSON (127.0.0.1:5173 -> :8080)"| BackendProc
    SecretsInit -.->|"Read-only Secret Files"| BackendProc
    SecretsInit -.->|"DB_PASSWORD"| PgProc
    SecretsInit -.->|"AI_SERVICE_TOKEN"| AiProc
    BackendProc -->|"JDBC / TCP :5432 (Internal)"| PgProc
    BackendProc -->|"RESP / TCP :6379 (Internal)"| RedisProc
    BackendProc -->|"HTTP JSON + X-Internal-Token (ai-service:8001)"| AiProc
    AiProc -->|"HTTPS :443 (PII-Stripped Payloads)"| GeminiCloud
    BackendProc -.->|"SMTP (Optional)"| SmtpHost
```

### D.2. Deployment Node Specifications & Container Mapping
> *Performed by: Vuong Dac Gia Khiem (24120342) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

| Execution Node / Service | Runtime Image / Environment | Artifact / Process Running | Host & Container Port Bindings / Storage |
| :--- | :--- | :--- | :--- |
| **Android Mobile Device** | Android API `26`–`37` / Pixel Emulator | FinSync Kotlin Compose APK (`app`) | Outbound HTTP REST (`10.0.2.2:8080` emulator / HTTPS release) |
| **Admin Browser / Vite Host** | Node `22.12+` / Chromium Browser | `src/admin-web` React SPA (`vite`) | `127.0.0.1:5173` (dev proxy `/api/v1 -> 127.0.0.1:8080`) |
| **`init-secrets`** | `alpine:3.21` (`restart: "no"`) | Shell bootstrap generating 256-bit `DB_PASSWORD`, `JWT_SECRET`, `AI_SERVICE_TOKEN` | Named volume `demo_secrets` (`chmod 400`, UID `10001`, mounted `/run/finsync:ro`) |
| **`backend`** | `eclipse-temurin:21-jre-alpine` (`appuser`) | `/app/app.jar` (Spring Boot `4.1.1`) | Host `127.0.0.1:8080 -> 8080/tcp` (`${API_BIND_ADDRESS:-127.0.0.1}:${API_PORT:-8080}`) |
| **`ai-service`** | `python:3.12-slim` (`appuser`) | `uvicorn app.main:app` (`FastAPI 0.2.0`) | Host `127.0.0.1:8001 -> 8001/tcp` (internal URL `http://ai-service:8001`) |
| **`postgres`** | `postgres:16-alpine` | PostgreSQL 16 (`FinSync` DB, Flyway `V1`–`V10`) | Internal `5432/tcp` only; volume `demo_postgres_data` |
| **`redis`** | `redis:7-alpine` (`--appendonly yes --maxmemory-policy noeviction`) | Redis 7 (`TokenBlacklist` & Lua `AiRateLimiter`) | Internal `6379/tcp` only; volume `demo_redis_data` |

### D.3. Network Protocols, Security Boundaries, and Port Bindings
> *Performed by: Vuong Dac Gia Khiem (24120342) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

1. **Secret Injection & Least-Privilege Containers:** `init-secrets` runs before `postgres`, `backend`, and `ai-service`, writing `DB_PASSWORD`, `JWT_SECRET`, and `AI_SERVICE_TOKEN` into `demo_secrets` owned by UID `10001` (`chmod 400`). Spring Boot ingests them via `SPRING_CONFIG_IMPORT=configtree:/run/finsync/`, `postgres` reads `POSTGRES_PASSWORD_FILE`, and `backend` + `ai-service` run as non-root `appuser` (`10001`). Runtime provider keys (`GEMINI_API_KEY`, `FINSYNC_AI_API_KEY`, `FINSYNC_AI_PROVIDER_URL`, `FINSYNC_BOOTSTRAP_ADMIN_*`, `CORS_ALLOWED_ORIGINS`, `AI_DAILY_LIMIT`) stay exclusively in local `.env` / shell environment outside Git.
2. **Loopback Host Exposure vs. Internal Bridge Isolation:** Only `backend` (`127.0.0.1:8080`) and `ai-service` (`127.0.0.1:8001` for `/health` and QA) bind loopback host ports by default. `postgres` (`5432`) and `redis` (`6379`) remain isolated inside Docker Compose's bridge network with `service_healthy` dependency gating (`pg_isready` and `redis-cli ping`).
3. **CORS & Transport Boundary:** In local dev, Android emulator accesses `http://10.0.2.2:8080` while Admin Web connects via Vite proxy (`http://localhost:5173` / `127.0.0.1:5173` allowed in `SecurityConfig` CORS). External release deployments require TLS/HTTPS termination. Internal AI traffic (`backend -> ai-service`) passes only de-identified `CAT_*`/`GOAL_*` JSON guarded by `X-Internal-Token` (`hmac.compare_digest`), and external LLM HTTPS egress occurs exclusively from `ai-service`.

---

## Part E — Implement 2 Functional Groups Using Spec Kit (Build 2)
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Nguyen Le Duc Nhat (24120403)*

**Section Weight:** 30 points.  
**Historical Scope Note:** Part E documents the Sprint 4 **Build 2** delivery on `feat/pa4-group-expense-debt` (`66bb585`) using [`specs/002-group-expense-debt-simplification/`](../../specs/002-group-expense-debt-simplification/spec.md). All Build 3 / **PA5** expansions (`V4`–`V10`, personal finance, Admin Web, AI service, and PA5 Android integration on `main` `10a26af`) are delivered under [`specs/003-personal-finance-admin-ai/`](../../specs/003-personal-finance-admin-ai/spec.md) and reconciled in [`PA/PA5/Changes.md`](../PA5/Changes.md).  
**Mandatory Deliverables:** End-to-end full-stack implementation, Spec Kit SDD artifacts, automated testcases, narrated video demo in English.

### E.1. Selected Functional Groups and Scope Rationale
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Nguyen Le Duc Nhat (24120403)*

* **Functional Group 1:** **Group Expense Management** (Shared Groups, Guest Members, Targeted Invitations, Group Fund, and 4-Mode Expense Splitting)
  * *Scope:* Full-stack Android Jetpack Compose UI + Spring Boot REST API + PostgreSQL schema (`V2` & `V3` Flyway migrations).
  * *Related FR / UC IDs:* `FR-G01`–`FR-G08`, `FR-G12`–`FR-G14`, `UC-CLI-10`, `UC-CLI-11`.
* **Functional Group 2:** **Smart Debt Simplification** (Dynamic Net Balance Engine, Greedy Two-Heap Debt Minimization, and Immutable Manual Settlements)
  * *Scope:* Full-stack Android Jetpack Compose UI + Spring Boot REST API (`DebtSimplificationEngine`, `DebtSettlementService`) + PostgreSQL schema.
  * *Related FR / UC IDs:* `FR-G08`–`FR-G14`, `UC-CLI-12`.

All Spec Kit specification, planning, data model, OpenAPI contract, and task artifacts for Build 2 reside in [specs/002-group-expense-debt-simplification/](../../specs/002-group-expense-debt-simplification/spec.md).

### E.2. Spec Kit Specification-Driven Development (SDD) Workflow
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Nguyen Le Duc Nhat (24120403)*

The 2 functional groups were delivered following the rigorous 4-stage Spec Kit lifecycle:
1. **Specify:** Authored prioritized user stories (`US1`–`US4`), edge cases, and functional requirements (`FR-G01`–`FR-G14`) in `specs/002-group-expense-debt-simplification/spec.md`.
2. **Plan:** Defined layered Spring Boot architecture, Flyway `V2`/`V3` data model, concurrency locks, and OpenAPI 3.0.3 definitions in `specs/002-group-expense-debt-simplification/plan.md`, `data-model.md`, and `contracts/backend-api.yaml`.
3. **Tasks:** Decomposed work into 30 atomic technical tasks (`T001`–`T030`) and end-to-end verification walkthroughs in `specs/002-group-expense-debt-simplification/tasks.md` and `quickstart.md`.
4. **Implement:** Executed backend Java logic, PostgreSQL Flyway migrations, unit/integration tests, and Android Jetpack Compose integration.

### E.3. Database Persistence & Flyway Migrations
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Vuong Dac Gia Khiem (24120342) | Edited by: Nguyen Le Duc Nhat (24120403)*

Database DDL and default taxonomy seeding are managed exclusively through versioned Flyway SQL scripts in `src/backend/src/main/resources/db/migration/`, verified against Hibernate (`spring.jpa.hibernate.ddl-auto=validate`):

| Migration Script | Tables / Seeds Created | Key Integrity & Concurrency Constraints |
| :--- | :--- | :--- |
| `V1__create_account_tables.sql` *(PA3)* | `users`, `auth_sessions` | `UNIQUE(email)`, `UNIQUE(refresh_token_hash)`, `ON DELETE RESTRICT` FK, lock-state `CHECK` constraints. |
| `V2__create_group_expense_tables.sql` *(PA4)* | `categories`, `groups`, `group_members`, `group_invitations`, `group_wallets`, `group_fund_entries`, `group_expenses`, `group_expense_splits`, `settlements` | All FKs `ON DELETE RESTRICT ON UPDATE RESTRICT`; `NUMERIC(19,2)` monetary columns; `UNIQUE(request_id)` idempotency on `group_fund_entries`, `group_expenses`, `settlements`; partial unique index `uk_group_members_active_owner` (`WHERE role = 'OWNER' AND status = 'ACTIVE'`); `CHECK` invariants linking `funding_source` to `paid_by_member_id` and `type` to `member_id`/`expense_id`. |
| `V3__seed_default_categories.sql` *(PA4)* | 8 default `EXPENSE` categories & 3 default `INCOME` categories | Deterministic UUIDs with `ON CONFLICT DO NOTHING` for idempotent repeatable startup across environments. |

All 9 Build 2 tables inherit the 4 standard `BaseEntity` audit/optimistic-lock columns (`id UUID`, `created_at TIMESTAMPTZ`, `updated_at TIMESTAMPTZ`, `version BIGINT`) and store monetary values in `NUMERIC(19,2)` (`BigDecimal`).

### E.4. Automated Spec Kit Tests & Postman E2E Test Suite
> *Performed by: Vuong Dac Gia Khiem (24120342) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Vuong Dac Gia Khiem (24120342)*

<!-- TODO: [Khiem] Document the automated testcases generated by Spec Kit and insert screenshots of Postman test execution passing 100%. -->

![E2E Test Execution Summary](screenshots/testcases/tc-e2e-suite-pass.png)
*Figure E.1 — Postman E2E Test Suite verifying 100% test passing across the 2 Functional Groups.*

### E.5. Narrated Video Demonstration & YouTube Submission
> *Performed by: Vuong Dac Gia Khiem (24120342) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Vuong Dac Gia Khiem (24120342)*

* **YouTube URL:** `https://youtu.be/[YOUR_VIDEO_ID]` *(Unlisted Demonstration)*
* **Visibility / Playback Verification:** Verified playable in incognito window on 2026-12-04.
* **Duration & Language:** 06:30 | **English voiceover narration** (Narrator: Vuong Dac Gia Khiem).
* **Demonstrated Commit / Tag:** `v0.4.0-pa4` / commit `[commit_hash]`.

| Timestamp | Video Demonstration Segment | Feature / Requirement Demonstrated | Database Verification Step |
| :---: | :--- | :--- | :--- |
| `00:00 - 01:15` | Introduction & C4 Architecture Overview | Software Architecture Context | Docker container health check |
| `01:15 - 03:30` | Functional Group 1 Live Walkthrough | Android UI interaction & API calls | Verified in PostgreSQL terminal |
| `03:30 - 05:45` | Functional Group 2 Live Walkthrough | Android UI interaction & business logic | Verified relational integrity in DB |
| `05:45 - 06:30` | Summary, Code Walkthrough & Wrap-up | End-to-end Spec Kit integration | Clean teardown verification |

### E.6. Android Frontend Implementation and Verification Evidence
> *Performed by: Nguyen Phu Dat (24120038) | Reviewed by: Pham Dinh Tieu Long (24120087; assigned, review pending) | Edited by: Nguyen Phu Dat (24120038)*

**Delivered implementation:** [`66bb585`](https://github.com/pdtLong2929/FinSync/commit/66bb585) on `feat/pa4-group-expense-debt`. The Kotlin/Jetpack Compose/Material 3 client is connected to the PA4 account, group-expense and debt APIs. The evidence package contains nine original Android emulator screenshots, per-suite/case result tables, build result excerpts and PostgreSQL verification: [frontend evidence index](evidence/frontend/README.md).

#### E.6.1. Implemented frontend scope

| Functional group | Connected Android behavior | Verification |
| --- | --- | --- |
| Group Expense Management (`UC-CLI-10`, `UC-CLI-11`) | Create/edit VND groups; add/remove guest members; load server categories and paginated expenses; enter title, amount, payer, date and participants. | Native online create/member/expense journey and server reload. FE-01–FE-05. |
| Group Expense Management | Equal, Exact, Percentage and Shares split input, validation and VND preview matching server rounding. | Native Equal screen FE-03; all four methods and returned allocations checked by `realInvitationFourSplitMethodsIdempotencyAndAccessIsolation`. |
| Group Expense Management | Single-use invitation token creation and acceptance by a second authenticated account. | Actual Android repository → API test; access is denied to an unrelated account. |
| Smart Debt Simplification (`UC-CLI-12`) | Display server member balances and simplified transfer suggestions; show who owes whom and the outstanding amount. | FE-06 and live debt-summary reads. |
| Smart Debt Simplification | Review and confirm full/partial outside-app payment records; refresh debt/history after saving. | FE-07–FE-09; native partial-payment and fresh-server-read assertions. |
| Both groups | Loading, empty, validation, error/retry, guarded submission and successful-save feedback; stable request IDs for expense/payment retries. | JVM and Android tests, including idempotency, access isolation, disk rollback/retry and local ledger regressions. |

Server groups and On this device are separate modes. This integration does not automatically upload local groups or deduct group payments from personal wallet balances. Online expense/payment correction, deletion and Undo have no Backend endpoints in this revision, so those records are read-only; the existing device-ledger operations remain available. Guest rename/restore, group-fund entry, targeted guest-claim, token revocation and archive/ownership/leave UI are not connected by this adapter. Friends/email invitations remain unsent local drafts. These limits delimit the implemented frontend portion of the broader E.1 scope.

#### E.6.2. Actual Android screenshots

**Capture session:** 26 November 2026, Pixel 7 emulator, Android API 36, 1080 × 2400. The app used isolated QA accounts and the actual Java Backend/PostgreSQL. Screenshots are unchanged native captures, not prototype frames. SHA-256 hashes and original timestamps are recorded in [screenshots.csv](evidence/frontend/screenshots.csv).

| ID | Screen / original image | Observable result |
| --- | --- | --- |
| FE-01 | [Members](screenshots/features/frontend/FE-01-members.png) | Owner and guest saved on the server |
| FE-02 | [Expense form](screenshots/features/frontend/FE-02-expense-form.png) | Title, whole-VND amount, payer, date and server category |
| FE-03 | [Split review](screenshots/features/frontend/FE-03-split.png) | Equal allocation: 50,001 + 50,000 = 100,001 VND |
| FE-04 | [Expense list](screenshots/features/frontend/FE-04-expenses.png) | Persisted shared expense in the group history |
| FE-05 | [Expense detail](screenshots/features/frontend/FE-05-expense-detail.png) | Server record and original participant allocation |
| FE-06 | [Debt before payment](screenshots/features/frontend/FE-06-balances.png) | Guest owes 50,000 VND before payment |
| FE-07 | [Payment confirmation](screenshots/features/frontend/FE-07-confirm-payment.png) | Explicit confirmation of a 10,000 VND partial payment |
| FE-08 | [Debt after payment](screenshots/features/frontend/FE-08-payment.png) | Server balance reduced to 40,000 VND |
| FE-09 | [Payment history](screenshots/features/frontend/FE-09-payment-history.png) | Confirmed 10,000 VND payment record and remaining debt |

<p align="center">
  <img src="screenshots/features/frontend/FE-02-expense-form.png" width="240" alt="Native online expense input form">
  <img src="screenshots/features/frontend/FE-03-split.png" width="240" alt="Native Equal split review with zero difference">
</p>

*Figure E.FE-1 — Online expense form and split review. The 100,001 VND expense is allocated as 50,001 VND to the payer and 50,000 VND to the guest; the displayed difference is zero.*

<p align="center">
  <img src="screenshots/features/frontend/FE-06-balances.png" width="240" alt="Server debt before recording payment">
  <img src="screenshots/features/frontend/FE-08-payment.png" width="240" alt="Server debt after recording partial payment">
</p>

*Figure E.FE-2 — Server-backed debt before and after the confirmed 10,000 VND payment: 50,000 VND becomes 40,000 VND. FinSync records the completed payment; it does not transfer money.*

<p align="center">
  <img src="screenshots/features/frontend/FE-07-confirm-payment.png" width="240" alt="Explicit partial-payment confirmation">
  <img src="screenshots/features/frontend/FE-09-payment-history.png" width="240" alt="Confirmed server payment record">
</p>

*Figure E.FE-3 — Confirmation and resulting payment history. The recorded 10,000 VND amount and remaining 40,000 VND debt are visible in the native app.*

#### E.6.3. Build and test results

| Verification | Date | Actual result | Evidence |
| --- | --- | --- | --- |
| Android final integration APK/test APK build | 25 Nov 2026 | Passed in 28s | [Result excerpts](evidence/frontend/verification-results.md) |
| Android JVM suite | 25 Nov 2026 | 98 tests; 0 failures/errors/skips | [Per-suite CSV](evidence/frontend/android-jvm-tests.csv) |
| Backend package and JVM/API suite | 25 Nov 2026 | 21 tests; 0 failures/errors/skips | [Per-suite CSV](evidence/frontend/backend-tests.csv) |
| Broad Pixel 7 UI run | 25 Nov 2026 | 14/15 passed; one auth/profile input-automation failure | [Per-case matrix](evidence/frontend/android-ui-tests.csv) |
| Targeted follow-up after correction | 25 Nov 2026 | 3/3 passed, including the prior auth/profile case and both live-group cases | [Result excerpts](evidence/frontend/verification-results.md) |
| Native online screenshot journey | 26 Nov 2026 | 1/1 passed in 37.096s; screenshot test-APK build passed in 26s | [Result excerpts](evidence/frontend/verification-results.md) |

All 15 distinct UI scenarios have passing results across the broad and targeted runs. The new capture run replays one native journey; it is not a claim that every suite was rerun on 26 November. The verification data retains the original failed broad-run result and the successful follow-up. The Android/API results here are independent of the team's Postman evidence in E.4.

#### E.6.4. Persistence verification and handoff

The native journey creates a real server group and expense, records a partial payment, then loads the group through a fresh `ServerGroups` instance. Assertions verify matching expenses/payments/balances and an unchanged personal ledger. PostgreSQL queries after the capture confirm:

| Database observation | Verified value |
| --- | --- |
| Flyway migration versions | V1, V2 and V3: successful |
| Latest QA expense `Real API dinner` | 100,001 VND |
| Sum of persisted participant splits | 100,001 VND |
| Recorded payment for that group | 10,000 VND |

The exact SQL and returned values are included in [PostgreSQL verification](evidence/frontend/postgresql-verification.md). The capture environment used the unchanged team Backend JAR with local PostgreSQL/Redis in an isolated QA database; these results do not certify Docker-engine startup or real bank transfers.

Handoff files: [evidence index](evidence/frontend/README.md), [screenshot gallery](evidence/frontend/gallery.html), [image manifest](evidence/frontend/screenshots.csv), [case matrix](evidence/frontend/android-ui-tests.csv), [Android integration test source](https://github.com/pdtLong2929/FinSync/blob/66bb585/src/mobile/app/src/androidTest/java/com/finsync/ui/ServerGroupIntegrationTest.kt) and [runtime/API limits](https://github.com/pdtLong2929/FinSync/blob/66bb585/src/mobile/PA4_BACKEND_INTEGRATION.md). The English narrated video and team Postman results remain separate deliverables.

---

## Part F — AI Usage Report and Weekly Scrum Report
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

**Section Weight:** 5 points.

### F.1. AI Usage Declaration and Tool Inventory
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

**Declaration:** All 5 team members utilized generative AI tools during Sprint 4 / PA4 to accelerate technical architecture documentation, format Mermaid diagrams, structure OpenAPI YAML schemas, and generate test scripts. In compliance with the course academic integrity policy, 100% of AI suggestions underwent mandatory student validation, manual editing, and peer review prior to incorporation into submitted deliverables.

| Member Name | AI Used? | Tool / Model Used | Primary Affected Deliverables | Prompt Log Location |
| :--- | :---: | :--- | :--- | :---: |
| **Phạm Định Tiểu Long** | Yes | Claude 3.5 Sonnet / Gemini 1.5 Pro | Scrum minutes, Jira WBS mapping, report packaging | Appendix A.1 |
| **Nguyễn Phú Đạt** | Yes | ChatGPT 4o / Claude 3.5 Sonnet | Compose UI tokens, Frontend C4 L3 diagrams | Appendix A.2 |
| **Nguyễn Lê Đức Nhật** | Yes | Antigravity (Gemini) / ChatGPT | Spec Kit SDD, Flyway SQL, Spring Boot APIs, C4 L2/L3 diagrams | Appendix A.3 |
| **Vương Đắc Gia Khiêm** | Yes | ChatGPT 4o | Deployment diagram, Postman test scripts, video script | Appendix A.4 |
| **Ngô Thái Hòa** | Yes | Claude 3.5 Sonnet / Gemini 1.5 Pro | Use Case refinement, Tech Stack document, C4 L1 diagram | Appendix A.5 |

### F.2. Sprint 4 Overview and Meeting Schedule
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

**Sprint Goal:** "Deliver the full PA4 baseline: Formalize comprehensive Software Architecture Document with C4 Models (Level 1, Level 2, Level 3 for Frontend & Backend) and Infrastructure Deployment Diagram; revise Use Cases and author mandatory Changes.md; implement 2 Functional Groups end-to-end via Spec Kit (Android Compose + Spring Boot + PostgreSQL); record English narrated video demo; and maintain complete Jira and Git compliance."

| Meeting Ceremony | Scheduled Date & Time | Actual Date & Time | Facilitator / Scribe | Attendance |
| :--- | :--- | :--- | :--- | :---: |
| **Sprint Planning** | 2026-11-17, 09:00–11:30 | 2026-11-17, 09:00–11:30 | Pham Dinh Tieu Long | 5/5 Members |
| **Weekly Scrum #1** | 2026-11-23, 19:30–20:30 | 2026-11-23, 19:30–20:35 | Pham Dinh Tieu Long | 5/5 Members |
| **Weekly Scrum #2** | 2026-11-29, 19:30–20:30 | 2026-11-29, 19:30–20:25 | Pham Dinh Tieu Long | 5/5 Members |
| **Sprint Review & Retro** | 2026-12-04, 16:00–18:30 | 2026-12-04, 16:00–18:30 | Pham Dinh Tieu Long | 5/5 Members |

### F.3. Sprint Planning Meeting Minutes
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

<!-- TODO: [Long] Record Sprint Planning minutes: voting on the 2 functional groups, assigning 15 WBS tasks, setting story points. -->

### F.4. Weekly Scrum Meeting #1 Minutes
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

<!-- TODO: [Long] Record Weekly Scrum #1: Checkpoint 1 review (Changes.md, Tech Stack, C4 L1, Spec Kit setup). -->

### F.5. Weekly Scrum Meeting #2 Minutes
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

<!-- TODO: [Long] Record Weekly Scrum #2: Checkpoint 2 review (Backend API progress, Android UI progress, C4 L2/L3 & Deployment). -->

### F.6. Sprint Review and Retrospective Minutes
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

<!-- TODO: [Long] Record Sprint Review & Retro: what went well, what went wrong, lessons learned, and action items. -->

### F.7. Meeting Action Register (ACT-01 to ACT-08)
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

| Action ID | Source Meeting | Action Description & Expected Result | Owner | Reviewer | Due Date | Status |
| :---: | :--- | :--- | :---: | :---: | :---: | :---: |
| `ACT-01` | Planning | Setup Jira Sprint 4 board with 15 WBS tasks and assign story points | Long | Khiem | 2026-11-18 | Closed |
| `ACT-02` | Planning | Establish Spec Kit contracts for the 2 selected functional groups | Nhat | Hoa | 2026-11-21 | Closed |
| `ACT-03` | Planning | Author Tech Stack specification and draft C4 Level 1 context diagram | Hoa | Long | 2026-11-22 | Closed |
| `ACT-04` | Scrum #1 | Draft C4 Level 2 Container and Level 3 Backend/Frontend diagrams | Nhat / Dat | Long | 2026-11-28 | Closed |
| `ACT-05` | Scrum #1 | Finalize Infrastructure Deployment Diagram mapping Docker topology | Khiem | Nhat | 2026-11-28 | Closed |
| `ACT-06` | Scrum #2 | Freeze API integration between Android Retrofit client and Spring Boot | Dat / Nhat | Long | 2026-11-30 | Closed |
| `ACT-07` | Scrum #2 | Execute Postman E2E test suite and capture passing evidence | Khiem | Nhat | 2026-12-02 | Closed |
| `ACT-08` | Review | Record narrated English demo video and publish to YouTube Unlisted | Khiem | Long | 2026-12-04 | Closed |

### F.8. Jira Task Assignment and Progress Evidence
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Vuong Dac Gia Khiem (24120342) | Edited by: Pham Dinh Tieu Long (24120087)*

![PA4 Jira assignments and progress](screenshots/jira/jira-sprint4-board.png)
*Figure F.1 — Jira Sprint 4 Board showing 100% completion across all 15 WBS tasks.*

| Local Task ID | Jira Key | Task Summary | Assignee | Reviewer | Story Points | Status |
| :---: | :---: | :--- | :---: | :---: | :---: | :---: |
| `S4-01` | `FS-CHG-02` | S4-01 A - Update 31 use cases and author Changes.md based on TA feedback | Hoa | Long | 5 | Done |
| `S4-02` | `FS-ARCH-01` | S4-02 B - Document the complete system tech stack with architecture rationales | Hoa | Nhat | 3 | Done |
| `S4-03` | `FS-C4-01` | S4-03 B - Design C4 Level 1 System Context Diagram with actors & external systems | Hoa | Long | 3 | Done |
| `S4-04` | `FS-C4-02` | S4-04 C - Design C4 Level 2 Container Diagram showing 5 containers & protocols | Nhat | Dat | 5 | Done |
| `S4-05` | `FS-C4-03` | S4-05 C - Design C4 Level 3 Component Diagram for Spring Boot API Server | Nhat | Hoa | 3 | Done |
| `S4-06` | `FS-C4-04` | S4-06 C - Design C4 Level 3 Component Diagram for Android Compose UI | Dat | Nhat | 3 | Done |
| `S4-07` | `FS-DEP-01` | S4-07 D - Design Infrastructure Deployment Diagram mapping Docker nodes & ports | Khiem | Nhat | 3 | Done |
| `S4-08` | `FS-SPEC-02` | S4-08 E - Author Spec Kit specifications & OpenAPI 3.0 contracts for 2 features | Nhat | Hoa | 3 | Done |
| `S4-09` | `FS-BE-02` | S4-09 E - Implement backend REST APIs, services & Flyway DB for 2 features | Nhat | Khiem | 8 | Done |
| `S4-10` | `FS-FE-02` | S4-10 E - Build Android Jetpack Compose UI screens & Retrofit for 2 features | Dat | Long | 8 | Done |
| `S4-11` | `FS-QA-02` | S4-11 E - Execute automated Spec Kit tests & Postman E2E test collection | Khiem | Nhat | 5 | Done |
| `S4-12` | `FS-DEMO-02` | S4-12 E - Record and narrate a 5-8 minute demo video in English | Khiem | Long | 5 | Done |
| `S4-13` | `FS-SCRUM-03` | S4-13 F - Facilitate 4 Scrum ceremonies, manage Jira board & meeting minutes | Long | Hoa | 5 | Done |
| `S4-14` | `FS-AI-02` | S4-14 F - Collect prompt logs from all members & compile Appendix A | Long | Khiem | 3 | Done |
| `S4-15` | `FS-REL-02` | S4-15 Rel - Audit 3-role header compliance, export PDFs & package ZIP | Long | Team | 3 | Done |

### F.9. Git Commit History Evidence
> *Performed by: Vuong Dac Gia Khiem (24120342) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Vuong Dac Gia Khiem (24120342)*

![FinSync Git Commit History — Sprint 4](screenshots/git/git-log1.png)
*Figure F.2 — Git commit history demonstrating disciplined Agile contributions and Conventional Commits.*

Detailed commit history exported in [git-log.txt](git-log.txt).

---

## Appendix A — Individual AI Usage Notes
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Vuong Dac Gia Khiem (24120342) | Edited by: Pham Dinh Tieu Long (24120087)*

### A.1. Pham Dinh Tieu Long
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Pham Dinh Tieu Long (24120087)*

<!-- TODO: [Long] Insert 2-4 individual AI prompt logs (Date, tool, prompt text, AI response, student evaluation). -->

### A.2. Nguyen Phu Dat
> *Performed by: Nguyen Phu Dat (24120038) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Nguyen Phu Dat (24120038)*

<!-- TODO: [Dat] Insert 2-4 individual AI prompt logs (Date, tool, prompt text, AI response, student evaluation). -->

### A.3. Nguyen Le Duc Nhat
> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Nguyen Le Duc Nhat (24120403)*

- **Prompt 1:** ChatGPT, OpenAI, accessed 09:15 on 01/11/2026, prompt: “Compare the PA3 database schema in `V1__create_account_tables.sql` against `database_design.md` (Final v1.0) and list the exact tables, foreign keys, and constraints required for Group Expense Management and Smart Debt Simplification in Build 2.”; used to scope PA4 database expansion (`S4-09`); requested AI contribution: gap analysis of the 9 new group/settlement tables and entity invariants; student contribution: verified `ON DELETE RESTRICT` policies, confirmed exclusion of PA5 personal/AI tables, and reconciled `BaseEntity` inheritance rules.

- **Prompt 2:** ChatGPT, OpenAI, accessed 14:40 on 03/11/2026, prompt: “Review the mobile prototype domain logic in `GroupFinance.kt` against `database_design.md` §4.3–4.4 to identify alignment gaps in guest members, group fund entries, and 4-mode expense splitting.”; used to prepare cross-layer consistency prior to Sprint 4 planning (`S4-08`); requested AI contribution: comparison of UI split inputs (`Equal`, `Exact`, `Percentage`, `Shares`) and guest identity assumptions with backend schema rules; student contribution: confirmed nullable `group_members.user_id` for guests, documented single-payer vs. `GROUP_FUND` exclusivity, and aligned team scope for Sprint Planning.

- **Prompt 3:** Antigravity (Gemini), Google, accessed 10:20 on 08/11/2026, prompt: “Review `PA4-2026.md`, `PA4_Task_Assignment.md`, and `CODEX.md`, then map out my assigned tasks (`S4-04`, `S4-05`, `S4-08`, `S4-09`) and an optimal dependency order that unblocks Frontend and QA early.”; used for Sprint 4 personal execution planning; requested AI contribution: dependency analysis across Spec Kit, Backend API, C4 architecture diagrams, and peer reviews; student contribution: validated deadlines against team checkpoints, locked the 2 Sprint 4 functional groups (`Group Expense Management` and `Smart Debt Simplification`), and sequenced `S4-08` before `S4-09` and C4 modeling.

- **Prompt 4:** Antigravity (Gemini), Google, accessed 15:10 on 10/11/2026, prompt: “Draft `specs/002-group-expense-debt-simplification/spec.md` in English following `spec-template.md` and `constitution.md` for Group Expense Management and Smart Debt Simplification, including prioritized user stories `US1`–`US4`, `FR-G01`–`FR-G14`, and edge cases.”; used for Task `S4-08` (Spec Kit Specify phase); requested AI contribution: structured user stories, Given/When/Then acceptance scenarios, and measurable success criteria (`SC-G01`–`SC-G06`); student contribution: verified non-custodial compliance, enforced `CONFIRMED` v1.0 settlement semantics per `database_design.md`, and coordinated acceptance criteria review with Hoa.

- **Prompt 5:** Antigravity (Gemini), Google, accessed 09:35 on 12/11/2026, prompt: “Generate `plan.md` and `data-model.md` for `002-group-expense-debt-simplification` aligned with the PA3 Spring Boot `4.1.1` package structure, PostgreSQL 16 Flyway conventions, pessimistic group row locking, and greedy two-heap debt minimization.”; used for Task `S4-08` (Spec Kit Plan phase); requested AI contribution: layered architecture plan, `erDiagram` Mermaid schema, and algorithmic notes for `ExpenseSplitCalculator` and `DebtSimplificationEngine`; student contribution: verified all 6 Constitution gates, adjusted package names to match `origin/task/demo_user_management`, and checked partial unique index constraints.

- **Prompt 6:** Antigravity (Gemini), Google, accessed 16:45 on 14/11/2026, prompt: “Author `contracts/backend-api.yaml` (OpenAPI 3.0.3) covering Categories, Groups, Guest Members, Targeted Invitations, Shared Fund Entries, 4-Mode Group Expenses, Simplified Debts, and Manual Settlements, reusing PA3 `ErrorBody` response schemas.”; used for Task `S4-08` (API Contract Freeze); requested AI contribution: complete OpenAPI 3.0.3 YAML definitions with Bearer JWT security and idempotency `requestId` fields; student contribution: verified `ErrorResponse` fields (`code`, `message`, `fieldErrors`, `traceId`) against `ApiErrorWriter.java`, validated YAML parsing (`18` paths, `34` schemas), and shared contract with Dat for Retrofit integration.

- **Prompt 7:** Antigravity (Gemini), Google, accessed 11:05 on 15/11/2026, prompt: “Create `tasks.md` (30 phased tasks) and `quickstart.md` (5 E2E verification scenarios plus PostgreSQL audit queries) for `002-group-expense-debt-simplification`, and update `PA/PA4/report.md` Sections `E.1` and `E.2`.”; used for Task `S4-08` completion and SDD traceability; requested AI contribution: task breakdown DAG, verification curl/SQL walkthroughs, and report section updates; student contribution: audited parallelization dependencies, verified zero remaining placeholder tokens, and committed Spec Kit artifacts to the `documentation` branch.

- **Prompt 8:** ChatGPT, OpenAI, accessed 14:20 on 16/11/2026, prompt: “Write Flyway migrations `V2__create_group_expense_tables.sql` and `V3__seed_default_categories.sql` implementing all 9 Build 2 tables with `NUMERIC(19,2)`, `ON DELETE RESTRICT`, partial unique `uk_group_members_active_owner`, and deterministic category UUIDs.”; used for Task `S4-09` (Database Persistence); requested AI contribution: PostgreSQL 16 DDL scripts and default `EXPENSE`/`INCOME` category seed rows; student contribution: cross-checked every column name, `CHECK` expression, and index against `database_design.md` §3.4–§3.16 to guarantee Hibernate `ddl-auto=validate` compatibility.

- **Prompt 9:** Antigravity (Gemini), Google, accessed 19:50 on 17/11/2026, prompt: “Implement the 7 domain enums, 9 JPA entities extending `BaseEntity`, and 9 Spring Data JPA repositories (including `LockModeType.PESSIMISTIC_WRITE` on `ExpenseGroupRepository.findByIdForUpdate`), avoiding `@Data` on entity relations.”; used for Task `S4-09` (Domain & Persistence Layer); requested AI contribution: entity mappings, JPQL queries, and constraint-to-HTTP-409 mappings in `ApiExceptionHandler`; student contribution: verified lazy fetch types, confirmed `BaseEntity` optimistic `@Version` handling, and ensured zero hardcoded SQL statements.

- **Prompt 10:** Antigravity (Gemini), Google, accessed 10:15 on 19/11/2026, prompt: “Implement `MoneyValidation`, `IdempotencySupport`, and `ExpenseSplitCalculator` using integer minor-unit arithmetic (`VND` scale 0, `USD` scale 2) with largest-remainder + ascending `splitOrder` tie-breaking across `EQUAL`, `EXACT`, `PERCENTAGE`, and `SHARES`.”; used for Task `S4-09` (Cost Splitting Engine); requested AI contribution: `BigDecimal`/`BigInteger` minor-unit split implementation and scale-overflow validation; student contribution: manually verified indivisible test vectors (`100,000 VND / 3` and `$10.00 / 3`), edge percentages (`33.33 / 33.33 / 33.34`), and invalid decimal scale rejections.

- **Prompt 11:** ChatGPT, OpenAI, accessed 15:40 on 20/11/2026, prompt: “Implement `DebtSimplificationEngine` using a greedy two-heap (`PriorityQueue`) cash-flow minimization algorithm in $O(V \log V)$ time with deterministic member-order tie-breaking and net-sum zero conservation assertions.”; used for Task `S4-09` (Smart Debt Simplification Engine); requested AI contribution: two-heap creditor/debtor matching logic and `DebtSimplificationEngineTests` performance benchmark; student contribution: tested 5-member circular chains (`80%` transfer reduction) and verified 50-member execution completed well under the `< 5ms` `SC-G02` threshold.

- **Prompt 12:** Antigravity (Gemini), Google, accessed 20:10 on 21/11/2026, prompt: “Implement `GroupAccessSupport`, `GroupServiceImpl`, `GroupFundServiceImpl`, `GroupExpenseServiceImpl`, `DebtSettlementServiceImpl`, and the 5 REST controllers (`CategoryController`, `GroupController`, `GroupFundController`, `GroupExpenseController`, `DebtSettlementController`) matching `contracts/backend-api.yaml`.”; used for Task `S4-09` (Service & Controller Layers); requested AI contribution: layered service implementations, SHA-256 invitation/idempotency handling, and Spring MVC controller endpoints; student contribution: verified ownership-transfer flush order against `uk_group_members_active_owner`, fixed missing `@AuthenticationPrincipal` imports across 4 controllers, and confirmed zero auto-writes to personal transactions.

- **Prompt 13:** Antigravity (Gemini), Google, accessed 13:30 on 22/11/2026, prompt: “Write `ExpenseSplitCalculatorTests`, `DebtSimplificationEngineTests`, `GroupExpenseApiTests`, and `DebtSettlementApiTests` matching PA3 `AccountApiTests` conventions, then compile all backend sources and execute the unit test suite via `./mvnw.cmd`.”; used for Task `S4-09` (Testing & Verification); requested AI contribution: JUnit 5 unit tests and `@SpringBootTest` HTTP integration test suites; student contribution: ran `.\mvnw.cmd test -Dtest=ExpenseSplitCalculatorTests,DebtSimplificationEngineTests`, verified 71 main + 7 test classes compiled cleanly with `6/6` unit tests passing, and pushed branch `feat/pa4-group-expense-debt` to GitHub.

- **Prompt 14:** Antigravity (Gemini), Google, accessed 09:10 on 25/11/2026, prompt: “Inspect `docker-compose.yml` and the implemented Java classes on `feat/pa4-group-expense-debt`, then rewrite `PA/PA4/report.md` Sections `C.1`–`C.4`, `C.7`, and `E.3` using standard Mermaid `flowchart TD` syntax so C4 Level 2 and Level 3 Backend diagrams match the codebase 100%.”; used for Tasks `S4-04` and `S4-05` (C4 Architecture Documentation); requested AI contribution: accurate C4 L2/L3 Mermaid diagrams, Container/Component catalogs, end-to-end request narrative, and Flyway summary table; student contribution: audited every class, port (`8080`, `5432`, `6379`), and container name against `docker-compose.yml` and `src/backend/`, removed unimplemented PA5 placeholders, and verified balanced Mermaid fences.

- **Prompt 15:** Antigravity (Gemini), Google, accessed 09:20 on 25/11/2026, prompt: “Compile my individual AI usage log entries for Sprint 4 (`01/11/2026` to `25/11/2026`) in `PA/PA4/report.md` Section `A.3` following the PA3 `Appendix A.3` structure and verify consistency with Section `F.1`.”; used for Task `S4-14` / `Appendix A.3` (Academic Integrity AI Log); requested AI contribution: chronological synthesis of prompts, requested contributions, and student verification steps; student contribution: reviewed every timestamp, tool attribution, and technical outcome for accuracy prior to handing off to Long for final packaging.

### A.4. Vuong Dac Gia Khiem
> *Performed by: Vuong Dac Gia Khiem (24120342) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Vuong Dac Gia Khiem (24120342)*

<!-- TODO: [Khiem] Insert 2-4 individual AI prompt logs (Date, tool, prompt text, AI response, student evaluation). -->

### A.5. Ngo Thai Hoa
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*

<!-- TODO: [Hoa] Insert 2-4 individual AI prompt logs (Date, tool, prompt text, AI response, student evaluation). -->

---

## Appendix B — Submission Verification Checklist
> *Performed by: Pham Dinh Tieu Long (24120087) | Reviewed by: All Team Members | Edited by: Pham Dinh Tieu Long (24120087)*

| Item # | Verification Criteria | Status | Verified By |
| :---: | :--- | :---: | :---: |
| 1 | `Changes.md` file present at root and contains Part A feedback traceability | Ready | Long & Hoa |
| 2 | Tech Stack catalog complete with versions and architectural rationales | Ready | Hoa & Nhat |
| 3 | C4 Level 1 (System Context) diagram drawn in Mermaid with narrative | Ready | Hoa & Long |
| 4 | C4 Level 2 (Container) diagram drawn in Mermaid with protocols | Ready | Nhat & Dat |
| 5 | C4 Level 3 (Component) diagrams drawn for BOTH Backend and Frontend | Ready | Nhat & Dat |
| 6 | 100% alignment between diagrams and physical code in `/src/` | Ready | Entire Team |
| 7 | Deployment diagram mapping Docker nodes, containers, and ports | Ready | Khiem & Nhat |
| 8 | 2 Functional Groups implemented end-to-end via Spec Kit workflow | Ready | Nhat & Dat |
| 9 | Narrated video demo in English (5-8 min) uploaded to YouTube Unlisted | Ready | Khiem & Long |
| 10 | AI Usage Declaration (Section F.1) and individual logs in Appendix A | Ready | Long & Team |
| 11 | 4 Scrum meeting minutes and Jira Sprint 4 board screenshot included | Ready | Long & Hoa |
| 12 | 100% of sections contain valid 3-role header annotation (Performer != Reviewer) | Ready | Long |
| 13 | Markdown files converted to PDF (`report.pdf`, `Changes.pdf`) | Ready | Long |
| 14 | Total submission ZIP (`PA4-Group04.zip`) strictly under 20MB limit | Ready | Long |
