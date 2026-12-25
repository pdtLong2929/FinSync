# C4 Model Level 1 — System Context Diagram & Architectural Narrative

> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*  
> *Document Scope: Part B (`S4-03`, updated for PA5 `main` `10a26af`) — FinSync (Group 04)*  
> *Language: English | Notation: C4 Model Level 1 (System Context) in Mermaid*

---

## 1. System Context Diagram (C4 Model Level 1)
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*

At C4 Level 1, the entire **FinSync Platform** (encompassing the Android Jetpack Compose app, React Admin Portal, Spring Boot `4.1.1` REST API, PostgreSQL `16` database, Redis `7` cache/rate limiter, and Python FastAPI AI microservice) is represented as a single cohesive software system at the center, illustrating its **human actors**, **verified external dependencies**, **trust boundaries**, and **high-level interactions** on `main` (`10a26af`).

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

    classDef person fill:#e8f1ff,stroke:#2b5b9e,color:#0f2544
    classDef system fill:#dff3e4,stroke:#2f7a47,color:#11331c
    classDef external fill:#f4f4f7,stroke:#696674,color:#25232c
    class User,GroupOwner,Admin person
    class FinSync system
    class LLMProvider,SMTPServer external
```

---

## 2. Architectural Narrative & Element Catalog
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*

### 2.1. Central Software System

* **FinSync Platform (`Software System`):**  
  FinSync is a unified non-custodial financial bookkeeping, collaborative debt optimization, administrative governance, and AI-assisted budgeting platform. Under its **strict non-custodial business principle**, FinSync operates purely as an accounting ledger and calculation engine: it **never** stores banking credentials, holds user funds, or initiates automated bank-to-bank transfers. All monetary settlements occur externally and are explicitly confirmed inside FinSync for transparent reconciliation.

### 2.2. Human Actors (Users & Stakeholders)

| Actor | Role & Responsibilities | Primary Interactions with FinSync | Implementation Status (`main` `10a26af`) |
| :--- | :--- | :--- | :--- |
| **Regular User** | Individual managing personal cash flow and savings discipline. | Registers/logs in via Android app; manages segregated `VND`/`USD` wallets (`CASH`, `BANK`, `CREDIT_CARD`, `E_WALLET`); logs personal transactions (with 7s Undo & `GROUP_MOVEMENT` links) and internal transfers; configures `WEEKLY`/`MONTHLY` budgets & `ALLOCATE`/`RELEASE` savings reserves; exports `.pdf`/`.xlsx` reports; views AI spending analysis & applies suggested monthly budgets. | **Implemented** across `src/mobile/` (`ServerPersonal`, `ServerReportEntry`, `AiAdvisorScreen`) and `src/backend/` (**17** controllers). |
| **Group Owner & Member** | Participant or organizer in shared living, travel, or event expense groups. | Creates shared groups; adds guest participants or invites users via single-use tokens; manages shared group funds; logs bills split via `EQUAL`, `EXACT`, `PERCENTAGE`, or `SHARES`; sends daily debt reminders; inspects simplified "Who owes Whom" transfers; confirms external settlements. | **Implemented** across `src/mobile/` (`ServerGroups`, `ServerGroupFlow`) and `src/backend/` (`Group*`, `DebtSettlementController`). |
| **System Administrator** | Platform operator responsible for governance and data integrity. | Signs into the React + TypeScript Admin Web portal using `ADMIN_WEB` login (`ROLE_ADMIN`); views non-private platform telemetry; searches and locks/unlocks user accounts (instant session revocation + immutable audit trail); manages default system categories and reference `USD/VND` exchange rates. | **Implemented** across `src/admin-web/` (`Overview`, `Users`, `Categories`, `ExchangeRates`) and `AdminController`. |

### 2.3. Verified External Systems & Scoped-Out Integrations

| External System | Integration Purpose | Data Exchanged & Direction | Implementation Status & Fallback Behavior |
| :--- | :--- | :--- | :--- |
| **External LLM Provider (`Google Gemini API` / OpenAI-Compatible)** | Powers the AI Financial Advisor to summarize prior-month finances, detect category anomalies, evaluate goal progress, and recommend monthly budgets. | **Outbound:** Strictly **de-identified financial aggregates** using opaque aliases (`CAT_1`, `GOAL_1`, currency code, baseline month counts, ratios — zero PII, notes, or UUIDs).<br/>**Inbound:** Schema-validated JSON advice checked against income-baseline caps. | **Implemented (`src/ai-service/`):** Backend (`HttpAiAdvisoryClient`) calls FastAPI (`ai-service:8001`, `30s` timeout + `1` retry), which invokes **Gemini (`gemini-2.5-flash`)** or OpenAI-compatible provider; degrades gracefully to deterministic `source = BASIC` on missing key, timeout, or invalid output. |
| **SMTP Mail Server (Optional)** | Delivers one-time password recovery tokens requested via `/api/v1/auth/password/forgot`. | **Outbound:** Reset token instructions sent via Spring `JavaMailSender`. | **Implemented Optional:** Active when `spring.mail.host` is configured; `SmtpPasswordResetNotifier` executes a redacted no-op log when SMTP is unconfigured in local/test runs. |

> **PA4 $\rightarrow$ PA5 Architectural Boundary Clean-up:** Earlier PA3–PA4 planning drafts depicted *Google OAuth2 (OIDC)*, *Banking SMS / Notification Gateways*, and *Cloud Object Storage (AWS S3 / Cloudinary)* as prospective external dependencies. In the finalized PA5 codebase (`main` `10a26af`): (1) authentication uses stateless email/password `HS256` JWT + Redis denylist + password reset tokens without OAuth2 social login; (2) Android `bank/` notification capture files were removed (`b17c7bb`) to preserve strict manual non-custodial boundaries; and (3) transaction attachments store validated metadata (`storage_key`, size, content type) in PostgreSQL `transaction_attachments` without AWS S3 SDK integration. Consequently, those unimplemented third-party nodes are omitted from the finalized PA5 C4 Level 1 diagram.

---

## 3. System Boundaries, Security Controls & Data Flows
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*

1. **Client-to-System Trust Boundary:**  
   Mobile (`src/mobile/`) and Admin Web (`src/admin-web/`) communicate exclusively with Spring Boot (`:8080`) over REST JSON (`Bearer` `HS256` JWT). Clients have zero network access to PostgreSQL (`5432`), Redis (`6379`), the internal AI microservice (`8001`), or external LLM API keys. Mobile stores tokens in process memory (`AuthSessionStore`), and Admin Web enforces `clientType = ADMIN_WEB` plus live Postgres `ROLE_ADMIN` verification (`SessionValidator`).
2. **Non-Custodial Financial Boundary:**  
   No external banking gateway connects to FinSync, and database schema checks in `ProductionHardeningApiTests` assert zero banking credential, card PAN, or PIN columns exist across all **23** tables (`V1`–`V10`).
3. **Privacy-Preserving AI Boundary (`BR-AI-03`):**  
   `AiAdvisoryEngine` strips emails, display names, transaction notes, group names, and raw UUIDs before crossing into `HttpAiAdvisoryClient` $\rightarrow$ `ai-service` (`X-Internal-Token`) $\rightarrow$ External LLM API, enforcing strict daily Redis Lua quotas (`5`/day by default).
4. **Immutable Governance & Audit Boundary:**  
   All Admin account lock/unlock and default category mutations capture `before_data`/`after_data` JSONB snapshots in `admin_audit_logs` (`V8`), while reference currency rates append immutably to `exchange_rates` (`V10`) without altering segregated `VND`/`USD` ledger balances.
