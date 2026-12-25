# FinSync — Master / PA5 Iteration Test Plan

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) & Ngô Thái Hòa (`24120051`) | Reviewed by: Phạm Định Tiểu Long (`24120087`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

| Field | Value |
|---|---|
| **Organization / Team** | Group 04 — CS300 / CSC13002 (HCMUS) |
| **Project Name** | FinSync — Personal Finance & Group Expense Manager with AI Advisor |
| **Document Title** | Master / PA5 Iteration Test Plan |
| **Document Identifier** | `FINSYNC-TP-PA5-001` |
| **Version** | `1.1` |
| **Date** | `25/Dec/2026` |
| **Target Code Branch** | `main` (Merged PA5 Release Candidate — see [Configuration Baseline](#15-references-and-configuration-baseline)) |
| **Documentation Location** | `documentation` branch (`PA/PA5/testing/test-plan/`) |

---

## Revision History

| Date | Version | Description | Author |
|---|---|---|---|
| 16/Dec/2026 | 1.0 | Initial Master / PA5 Iteration Test Plan synthesized from RUP Test Plan template, PA1–PA4 specifications, and pre-merge backend/AI/mobile baseline. | Vương Đắc Gia Khiêm (QA Lead) & Ngô Thái Hòa (AI/Documentation Lead) |
| 25/Dec/2026 | 1.1 | Aligned target baseline to merged `main` branch (`10a26af`); promoted React/Playwright Admin Web portal (`src/admin-web`) from Exclusions into full functional/UI/security scope; updated Android test inventory (`19` JVM + `37` Compose UI suites including `Pa5ServerSmokeTest` & `UnifiedPa5LedgerTest`), `docs/` paths, and PA5 attribution conventions. | Vương Đắc Gia Khiêm (QA Lead) & Ngô Thái Hòa (AI/Documentation Lead) |

---

## Table of Contents

1. [Introduction](#1-introduction)
   - [1.1 Purpose](#11-purpose)
   - [1.2 Scope](#12-scope)
   - [1.3 Intended Audience](#13-intended-audience)
   - [1.4 Document Terminology and Acronyms](#14-document-terminology-and-acronyms)
   - [1.5 References and Configuration Baseline](#15-references-and-configuration-baseline)
   - [1.6 Document Structure](#16-document-structure)
2. [Evaluation Mission and Test Motivation](#2-evaluation-mission-and-test-motivation)
   - [2.1 Background](#21-background)
   - [2.2 Evaluation Mission](#22-evaluation-mission)
   - [2.3 Test Motivators](#23-test-motivators)
3. [Target Test Items](#3-target-test-items)
4. [Outline of Planned Tests](#4-outline-of-planned-tests)
   - [4.1 Outline of Test Inclusions](#41-outline-of-test-inclusions)
   - [4.2 Outline of Other Candidates for Potential Inclusion](#42-outline-of-other-candidates-for-potential-inclusion)
   - [4.3 Outline of Test Exclusions](#43-outline-of-test-exclusions)
5. [Test Approach](#5-test-approach)
   - [5.1 Initial Test-Idea Catalogs and Other Reference Sources](#51-initial-test-idea-catalogs-and-other-reference-sources)
   - [5.2 Testing Techniques and Types](#52-testing-techniques-and-types)
     - [5.2.1 Data and Database Integrity Testing](#521-data-and-database-integrity-testing)
     - [5.2.2 Function Testing](#522-function-testing)
     - [5.2.3 Business Cycle Testing](#523-business-cycle-testing)
     - [5.2.4 User Interface Testing](#524-user-interface-testing)
     - [5.2.5 Performance Profiling](#525-performance-profiling)
     - [5.2.6 Load Testing](#526-load-testing)
     - [5.2.7 Stress Testing](#527-stress-testing)
     - [5.2.8 Volume Testing](#528-volume-testing)
     - [5.2.9 Security and Access Control Testing](#529-security-and-access-control-testing)
     - [5.2.10 Failover and Recovery Testing](#5210-failover-and-recovery-testing)
     - [5.2.11 Configuration Testing](#5211-configuration-testing)
     - [5.2.12 Installation Testing](#5212-installation-testing)
6. [Entry and Exit Criteria](#6-entry-and-exit-criteria)
   - [6.1 Test Plan](#61-test-plan)
   - [6.2 Test Cycles](#62-test-cycles)
7. [Deliverables](#7-deliverables)
   - [7.1 Test Evaluation Summaries](#71-test-evaluation-summaries)
   - [7.2 Reporting on Test Coverage](#72-reporting-on-test-coverage)
   - [7.3 Perceived Quality Reports](#73-perceived-quality-reports)
   - [7.4 Incident Logs and Change Requests](#74-incident-logs-and-change-requests)
   - [7.5 Smoke Test Suite and Supporting Test Scripts](#75-smoke-test-suite-and-supporting-test-scripts)
   - [7.6 Additional Work Products](#76-additional-work-products)
8. [Testing Workflow](#8-testing-workflow)
9. [Environmental Needs](#9-environmental-needs)
   - [9.1 Base System Hardware](#91-base-system-hardware)
   - [9.2 Base Software Elements in the Test Environment](#92-base-software-elements-in-the-test-environment)
   - [9.3 Productivity and Support Tools](#93-productivity-and-support-tools)
   - [9.4 Test Environment Configurations](#94-test-environment-configurations)
10. [Responsibilities, Staffing, and Training Needs](#10-responsibilities-staffing-and-training-needs)
    - [10.1 People and Roles](#101-people-and-roles)
    - [10.2 Staffing and Training Needs](#102-staffing-and-training-needs)
11. [Iteration Milestones](#11-iteration-milestones)
12. [Risks, Dependencies, Assumptions, and Constraints](#12-risks-dependencies-assumptions-and-constraints)
13. [Management Process and Procedures](#13-management-process-and-procedures)
    - [13.1 Measuring and Assessing the Extent of Testing](#131-measuring-and-assessing-the-extent-of-testing)
    - [13.2 Assessing the Deliverables of this Test Plan](#132-assessing-the-deliverables-of-this-test-plan)
    - [13.3 Problem Reporting, Escalation, and Issue Resolution](#133-problem-reporting-escalation-and-issue-resolution)
    - [13.4 Managing Test Cycles](#134-managing-test-cycles)
    - [13.5 Traceability Strategies](#135-traceability-strategies)
    - [13.6 Approval and Signoff](#136-approval-and-signoff)

---

## 1. Introduction

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Phạm Định Tiểu Long (`24120087`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 1.1 Purpose

The purpose of this Master / PA5 Iteration Test Plan is to gather all information necessary to plan, execute, and control the verification and validation effort for **FinSync** across Sprint 5 / PA5 integration, regression, hardening, and release-candidate evaluation. It serves as the top-level quality engineering plan used by the Project Manager, QA/DevOps Lead, and engineering leads to direct testing activities on the integrated **`main`** codebase.

This Test Plan for **FinSync** supports the following objectives:

- Identifies all target test items across the Spring Boot backend API (`src/backend`), the Python FastAPI AI Financial Advisor microservice (`src/ai-service`), the React Admin Web portal (`src/admin-web`), the Android Jetpack Compose mobile client (`src/mobile`), the PostgreSQL/Redis persistence layer, and the Docker Compose runtime stack (`docker-compose.yml`).
- Identifies the evaluation mission, business rules, non-functional requirements (NFRs), and technical risks motivating each test area.
- Defines concrete testing techniques, oracles, tools, and success criteria covering functional, data integrity, business cycle, UI (Mobile + Admin Web), performance/load/stress/volume, security, failover/recovery, configuration, and installation testing.
- Identifies the required hardware/software environments, staffing roles, iteration milestones, and effort boundaries for Group 04.
- Lists all verifiable test deliverables, coverage metrics, defect-management procedures, and traceability matrices required for PA5 submission and live defense.

### 1.2 Scope

This Test Plan governs **Unit**, **Integration**, **API/Contract**, **Mobile Compose UI**, **Browser Playwright E2E**, **System/End-to-End (E2E)**, and **Non-Functional** testing for the integrated FinSync PA5 release candidate on **`main`**. Testing spans:

- **Functionality & Business Logic:** Account & JWT session lifecycle (`UC-ACC-01..02`), Personal Wallets & Transfers (`UC-CLI-01..03`), Personal Transactions & Undo (`UC-CLI-04..07`, `UC-DL-02`), Budgets & Alerts (`UC-CLI-08`, `UC-DL-14`), Savings Goals, Reports & Export (`UC-CLI-09`, `UC-DL-13`), Groups, Shared Funds, Expense Splitting, Debt Simplification, Settlements & Refunds (`UC-CLI-10..12`, `UC-DL-05..08`), Offline Queue & Conflict Resolution (`UC-DL-12`), Administrative Web Console Governance & Reference Exchange Rates (`UC-ADM-01..04`), and AI Financial Advisory with rule-based fallback (`UC-AI-01..06`).
- **Quality Attributes:** Data/database integrity (exact VND/USD arithmetic, zero-sum group ledgers, concurrency safety), Android & Admin Web UI usability, accessibility, and cross-browser support (`NFR-U1..U6`, `NFR-C2`), performance/load/stress/volume (`NFR-P1..P7`), security & privacy (`NFR-S1..S9`), failover/recovery (`NFR-R1..R8`), and deployment/compatibility (`NFR-C1..C4`, `NFR-M1..M6`).

**High-level Scope Exclusions:** Real bank account integrations, live payment gateway deductions, iOS clients, obsolete PA4 raw bank-SMS parsing modules (removed during `main` consolidation), multi-item automated receipt OCR, live stress testing against paid external LLM quotas, and cloud multi-region disaster recovery (detailed with justifications in Section 4.3).

### 1.3 Intended Audience

This Test Plan is intended for four primary stakeholder groups involved in delivering and evaluating FinSync:

- **Course Instructors and Teaching Assistants (HCMUS — CS300 / CSC13002):** Reviewers who verify that Group 04 systematically validates every modeled use case, non-custodial business rule, NFR target, and architectural invariant prior to final grading and PA5 defense.
- **Project Manager / Business Analyst (Phạm Định Tiểu Long):** Uses this plan to track test progress against Sprint 5 milestones, enforce entry/exit gates, triage scope risks, and sign off on release readiness.
- **QA & DevOps Lead (Vương Đắc Gia Khiêm):** Uses this plan as the operational blueprint for maintaining test environments, executing automated suites (Maven, `pytest`, Gradle/ADB, Playwright) and JMeter/Postman runs, verifying backup/restore drills, and compiling test evaluation summaries.
- **Backend, Frontend, and AI Engineers (Nguyễn Lê Đức Nhật, Nguyễn Phú Đạt, Ngô Thái Hòa):** Use this plan to align unit, contract, integration, Compose UI, and Playwright E2E tests with shared oracles, privacy constraints, financial precision rules, and regression expectations.

### 1.4 Document Terminology and Acronyms

Project-wide domain terms are maintained in the Vision Document (`docs/requirements/glossary.md` on `main` and `PA/PA3/report.md` on `documentation`). Terms and acronyms specific to this Test Plan are listed below:

| Term / Acronym | Definition |
|---|---|
| **BASIC Mode (AI Fallback)** | Deterministic rule-based analysis generated by the backend (`AiAdvisoryServiceImpl`) when the FastAPI `ai-service` or external LLM provider times out (>30s), fails, lacks an API key, or returns schema-invalid output (`BR-AI-05`, `BR-AI-09`). |
| **Non-Custodial Bookkeeping** | Core FinSync architectural boundary (`BR-FIN-01`): FinSync records transactions, balances, and debts manually; it never accesses real banking credentials or initiates monetary transfers. |
| **Debt Simplification** | Graph-based minimum-cash-flow optimization reducing multi-member debt cycles into the minimum number of settlement transfers while preserving each member's exact net position (`NFR-P5`, `NFR-R3`). |
| **VND / USD Scale** | Monetary precision invariant (`NFR-R3`): VND uses 0 decimal places (whole đồng via `MoneyValidation.allowedScale`), USD uses 2 decimal places (cents), with deterministic `HALF_UP` rounding and zero unallocated remainder. |
| **JWT / Redis Blacklist** | JSON Web Token authentication (`NFR-S3`) paired with Redis 7 session revocation (`BR-SEC-02`) so locked accounts or logged-out tokens are rejected within <2 seconds. |
| **RBAC** | Role-Based Access Control enforcing separation between `ROLE_USER` (mobile client, `MOBILE`) and `ROLE_ADMIN` / `SUPER_ADMIN` (Admin Web portal, `clientType=ADMIN_WEB`, endpoints under `/api/v1/admin/**`). |
| **PII** | Personally Identifiable Information (names, emails, phone numbers, transaction notes, receipts, credentials) strictly prohibited in `ai-service` payloads (`BR-AI-03`, `NFR-S7`). |
| **Idempotency / Replay** | Re-sending the same operation (e.g., offline queued transaction or settlement confirmation) without creating duplicate ledger effects (`C5`, `NFR-R6`). |
| **Flyway** | Versioned SQL database migration engine managing schema evolution `V1` through `V10` across PostgreSQL 16 (`NFR-M4`). |
| **Compose UI Test** | Android instrumented UI testing using `androidx.compose.ui:ui-test-junit4` and `AndroidJUnitRunner` executing against Android emulators/devices (API 26–37). |
| **Playwright E2E** | Browser end-to-end UI testing framework (`@playwright/test`) executing Admin Web workflows (`src/admin-web/tests/`) against the Vite portal and Spring Boot backend. |
| **SUT / TOT** | System Under Test / Target of Test. |

### 1.5 References and Configuration Baseline

#### Software Configuration Baseline
To ensure traceability before and after branch merges without duplicating branch references across this plan, the verified repository baseline is centralized below:

| Artifact Scope | Repository Branch | Reference Commit / Location | Integration Notes |
|---|---|---|---|
| **Target Source Code & Runtime Stack** | `main` (`origin/main`) | `10a26af` (`README.md`, `docker-compose.yml`, `src/`, `scripts/`, `docs/`) | Unified production-candidate baseline consolidating Backend (`df03cc6`), AI Service (`7cd3724`), React Admin Web + PA5 Android UI (`97c17e7`), obsolete-file cleanup (`b17c7bb`), and budget/goal progress updates (`10a26af`). Obsolete pre-merge `PA/` artifacts were removed from `main` (`3e9aae3`). |
| **Project Documentation, PA Reports & Test Evidence** | `documentation` (`origin/documentation`) | `57c20b5` (`PA/PA1`–`PA/PA5`, `specs/003-personal-finance-admin-ai/`) | Central archive holding PA1–PA4 deliverables, PA3 use-case specifications & prototypes, PA4 SAD, PA5 Spec Kit OpenAPI contracts, and PA5 workspace (`PA/PA5/testing/`). |

#### Reference Documents

| Ref ID | Document / Artifact Title | Version / Branch | Date | Location / Source |
|---|---|---|---|---|
| REF-01 | PA1 Project Proposal, App Survey & Team Contract | PA1-2026 (`documentation`) | Oct 2026 | `PA/PA1/report.md` |
| REF-02 | PA2 Project Plan, Vision Document & NFR Baseline | PA2-2026 (`documentation`) | Oct 2026 | `PA/PA2/report.md` |
| REF-03 | PA3 Revised Project Plan, Vision & Use-Case Model | PA3-2026 (`documentation`) | Nov 2026 | `PA/PA3/report.md` |
| REF-04 | Client Use-Case Catalogue (`UC-CLI-01` to `UC-CLI-12`) | v1.0 (`documentation`) | Nov 2026 | `PA/PA3/use-cases/client-use-cases.md` |
| REF-05 | Admin & Account Use-Case Catalogue (`UC-ACC-01..02`, `UC-ADM-01..04`) | v1.0 (`documentation`) | Nov 2026 | `PA/PA3/use-cases/admin-account-use-cases.md` |
| REF-06 | Data & Logic Use-Case Catalogue & Backend Notes (`UC-DL-02..14`) | v2.0 (`documentation`) | Nov 2026 | `PA/PA3/use-cases/data-logic-use-cases.md`, `data-logic-backend-notes.md` |
| REF-07 | AI Financial Advisor Use-Case Specifications (`UC-AI-01` to `UC-AI-06`) | v1.0 (`documentation`) | Nov 2026 | `PA/PA3/use-cases/uc-ai-features.md` |
| REF-08 | PA4 Software Architecture Document (RUP SAD & C4 Models) | PA4-2026 (`documentation`) | Dec 2026 | `PA/PA4/report.md`, `PA/PA4/rup_sad.docx` |
| REF-09 | PA5 Spec Kit Contracts (OpenAPI Backend & AI Service) & PA5 Task Allocation | `documentation` (`57c20b5`) | Dec 2026 | `specs/003-personal-finance-admin-ai/contracts/`, `PA/PA5/PA5-2026.md`, `PA/PA5/PA5_Task_Assignment.md` |
| REF-10 | FinSync Repository Docs & Runtime Baseline (`main`) | `main` (`10a26af`) | Dec 2026 | `README.md`, `docker-compose.yml`, `docs/`, `src/admin-web/README.md`, `src/mobile/FRONTEND_STATUS.md`, `scripts/seed-demo.ps1` |
| REF-11 | RUP Master / Iteration Test Plan Template | v1.0 | 2026 | Course Template Attachment (30 pages) |

### 1.6 Document Structure

Following the RUP Test Plan standard, this document is organized as follows:

- **Sections 2–4** define the evaluation mission, test motivators, concrete target test items across all modules on `main`, and explicit test inclusions/exclusions.
- **Section 5** details the testing approach and specifies all 12 testing techniques (from Data Integrity to Installation Testing) with objectives, techniques, oracles, tools, success criteria, and special considerations.
- **Sections 6–8** establish entry/exit criteria, suspension rules, test deliverables (including the Requirements-to-Tests Traceability Matrix), and the end-to-end testing workflow.
- **Sections 9–13** specify hardware/software environments, team responsibilities, iteration milestones, risk/dependency/assumption/constraint registers, and test management/signoff procedures.

---

## 2. Evaluation Mission and Test Motivation

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) & Ngô Thái Hòa (`24120051`) | Reviewed by: Phạm Định Tiểu Long (`24120087`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 2.1 Background

University students, roommates, and young professionals routinely rely on disconnected tools to manage daily finances: standalone personal finance apps (such as *Money Lover*) track private budgets and wallets but lack collaborative debt simplification, while bill-splitting tools (such as *Splitwise*) manage shared tabs without personal net-worth dashboards, savings goals, or proactive spending advice. FinSync bridges this gap by unifying personal finance management, smart group expense splitting, administrative governance, and an AI Financial Advisor within one non-custodial bookkeeping ecosystem.

On the integrated `main` codebase, FinSync is realized as a four-module multi-tier system backed by Docker Compose (`docker-compose.yml`):

1. **Spring Boot 4.1.1 / Java 21 Backend (`src/backend`, `fin-sync-api`):** Exposes 17 REST controllers under `/api/v1/**` with OpenAPI 3 documentation (`springdoc-openapi 3.0.2`), PostgreSQL 16 persistence across 22 tables managed by Flyway `V1..V10`, and Redis 7 for JWT session tracking, revocation blacklists, and rate-limit state.
2. **FastAPI Python AI Microservice (`src/ai-service`, `finsync-ai-service 0.2.0`):** Internal service on port `8001` authenticated via shared secret `X-Service-Token` (`/run/finsync/AI_SERVICE_TOKEN`), validating aggregated-only spending inputs, invoking Google Gemini (`gemini-2.5-flash` or configured model) or OpenAI-compatible models, and enforcing strict JSON schema validation.
3. **Admin Web Portal (`src/admin-web`, `finsync-admin`):** React `19.2.0` + TypeScript `~5.9.3` + Vite `^7.3.0` administrative web console (`App.tsx`, `api.ts`, `screens.tsx`) supporting admin authentication (`clientType=ADMIN_WEB`), user registry search/pagination, instant session-revoking lock/unlock, global default category management, VND/USD reference exchange rates with history, and platform operational statistics.
4. **Android Mobile Client (`src/mobile`):** Native Kotlin `2.2.10` + Jetpack Compose (`composeBom 2026.02.01`, Material 3, Soft Liquid / Pearl Chrome design system) application targeting Android API `26–37`, integrating personal wallets, offline transaction tracking, budgets/goals usage progress, group expense splitting & settlements, financial reports/exports, and the AI Financial Advisor (`ui/reports/AiAdvisorScreen.kt`).

Because financial ledger accuracy, privacy of AI prompts, real-time session revocation from Admin Web, cross-tier integration after branch merges, and graceful degradation under external AI failures directly determine user trust and PA5 grading outcomes, a unified Test Plan covering all four modules is required before final signoff and live defense.

### 2.2 Evaluation Mission

The evaluation mission for the PA5 Master / Iteration testing cycle is to:

- **Verify specification conformance:** Confirm that all 32 modeled use cases (`UC-CLI-01..12`, `UC-ACC-01..02`, `UC-ADM-01..04`, `UC-AI-01..06`, `UC-DL-02..14`) and all business rules (`BR-FIN-01..03`, `BR-SEC-01..02`, `BR-AI-01..09`) operate consistently across backend, AI service, Admin Web, and Android client after integration into `main`.
- **Detect high-severity defects early:** Uncover financial arithmetic bugs (rounding drift, negative balances, concurrent overdraws, settlement corruption), authorization bypasses, React/API contract mismatches, and AI schema validation failures before PA5 defense.
- **Assess non-functional quality risks:** Measure performance (`NFR-P1..P7`), security & RBAC (`NFR-S1..S9`), reliability/offline resilience (`NFR-R1..R8`), usability/accessibility/browser compatibility (`NFR-U1..U6`, `NFR-C2`), and reproducibility (`NFR-C1..C4`, `NFR-M1..M6`).
- **Advise stakeholders on release readiness:** Provide objective test coverage, pass/fail evidence, and defect risk summaries so the PM and Course Staff can certify the Final Build for PA5 live demonstration.

### 2.3 Test Motivators

Testing priorities are driven directly by the following project motivators:

- **Financial Correctness & Non-Custodial Invariants (`BR-FIN-01..03`, `NFR-R3`, `NFR-R7`, `NFR-R8`, Risks `R7`, `R9`):** Exact VND (scale 0) and USD (scale 2) arithmetic, deterministic split remainders, zero-sum group ledgers, recipient-only settlement confirmation, immutable historical exchange rates, and atomic concurrent wallet transfers.
- **AI Privacy, Cost Control & Fault Tolerance (`BR-AI-01..09`, `NFR-P4`, `NFR-S7`, `NFR-R4`, Risk `R4`):** Zero PII leakage in `ai-service` payloads, strict JSON & budget-sum validation, daily limit of 5 requests/user, 30-second timeout + single retry, and seamless fallback to deterministic `BASIC` analysis without altering user budgets/wallets.
- **Security, Admin Governance & Instant Access Revocation (`BR-SEC-01..02`, `NFR-S1..S9`, `NFR-C2`, Risk `R6`):** BCrypt hashing, strict RBAC (`ROLE_ADMIN` on Admin Web vs `ROLE_USER` on Mobile), Redis blacklist invalidation under 2 seconds when an Admin locks a user account via `src/admin-web`, secret isolation via Docker `init-secrets`, and CORS enforcement.
- **Post-Merge Cross-Tier Integration & Offline Durability (`UC-DL-12`, `NFR-R5`, `NFR-R6`, Risks `R5`, `R8`):** Clean end-to-end communication across Android ↔ Spring Boot ↔ FastAPI ↔ PostgreSQL/Redis and React Admin Web ↔ Spring Boot after merging feature branches, offline personal queue durability across restart, and 3x idempotent replay.
- **User Experience & Demo Reproducibility (`NFR-U1..U6`, `NFR-R1`, `NFR-C1..C3`, Risk `R2`):** Android API 26–37 compatibility, 150% font scaling, >=48 dp touch targets, Chrome/Edge/Firefox Admin Web compatibility, and one-command Docker + `scripts/seed-demo.ps1` / `src/admin-web/seed-pa5-demo.ps1` demo readiness.

---

## 3. Target Test Items

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Nguyễn Lê Đức Nhật (`24120403`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

The following table inventories all software, infrastructure, and supporting test items targeted by this Test Plan on **`main`**, grouped by subsystem and prioritized relative to the evaluation mission:

| Category | Target Test Item | Codebase / Artifact (`main`) | Priority | Key Motivators |
|---|---|---|---|---|
| **Backend API** | Account, Auth & Profile Service | `AuthController`, `UserController`, `AccountServiceImpl`, `JwtTokens`, `TokenBlacklist`, `V1`, `V4` | Critical | `UC-ACC-01..02`, `NFR-S1..S3`, `NFR-S9` |
| **Backend API** | Personal Wallets, Transfers & Transactions | `WalletController`, `WalletTransferController`, `PersonalTransactionController`, `CategoryController`, `V3`, `V5` | Critical | `UC-CLI-01..07`, `UC-DL-02`, `NFR-R3`, `NFR-P1` |
| **Backend API** | Budgets, Savings Goals, Reports & Notifications | `BudgetController`, `SavingsGoalController`, `ReportController`, `NotificationController`, `V6`, `V7` | High | `UC-CLI-08..09`, `UC-DL-13..14`, `NFR-U6` |
| **Backend API** | Group Expenses, Shared Funds, Debt Simplification & Settlements | `GroupController`, `GroupExpenseController`, `GroupFundController`, `DebtSettlementController`, `V2` | Critical | `UC-CLI-10..12`, `UC-DL-05..08`, `NFR-P5`, `NFR-R7` |
| **Backend API** | Admin Governance, Audit Logs & Reference Exchange Rates | `AdminController`, `ExchangeRateController`, `V8`, `V10` | High | `UC-ADM-01..04`, `BR-SEC-01..02`, `NFR-P7`, `NFR-R8` |
| **Backend API** | AI Advisory Orchestrator & BASIC Fallback Engine | `AiAdvisoryController`, `AiAdvisoryServiceImpl`, `V9` | Critical | `UC-AI-01..06`, `BR-AI-01..09`, `NFR-P4`, `NFR-R4` |
| **AI Microservice** | FastAPI Internal Analysis Service & LLM Adapter | `src/ai-service/app/main.py`, `schemas.py`, `Dockerfile`, `pyproject.toml` | Critical | `BR-AI-03..05`, `NFR-S7`, `X-Service-Token`, VND/USD precision |
| **Admin Web Portal** | React 19 + TypeScript Admin Web Application | `src/admin-web/src/` (`App.tsx`, `api.ts`, `screens.tsx`, `styles.css`, `main.tsx`), `vite.config.ts`, `playwright.config.ts` | High | `UC-ADM-01..04`, `BR-SEC-01..02`, `NFR-C2`, `NFR-S4` |
| **Mobile Client** | Android Kotlin / Jetpack Compose App (Core, Groups, Reports, Budgets/Goals, AI Advisor) | `src/mobile/app/src/main/java/com/finsync/` (`MainActivity`, `auth/AccountHttp`, `auth/HttpAuthRepository`, `ui/reports/AiAdvisorScreen`, `LiquidReportsHome`, `ui/**`) | Critical | `UC-CLI-01..12`, `UC-AI-01..06`, `NFR-P2`, `NFR-U1..U6`, `NFR-C1` |
| **Data & Cache** | PostgreSQL 16 Schema (22 Tables) & Redis 7 Session/Blacklist Store | `V1`–`V10` Flyway migrations, `postgres:16-alpine`, `redis:7-alpine` | Critical | `NFR-M4`, `NFR-R2`, `NFR-S3`, `BR-SEC-02` |
| **Deployment & Tooling** | Containerized Runtime & Demo Seeders | `docker-compose.yml` (`init-secrets`, `postgres`, `redis`, `backend`, `ai-service`), `.env.example`, `scripts/seed-demo.ps1`, `src/admin-web/seed-pa5-demo.ps1` | High | `NFR-C3`, `NFR-R1`, `NFR-S5` |
| **External Dependencies** | External LLM APIs (Google Gemini / OpenAI-Compatible), Android Keystore, SMTP Mail | Configurable via `GEMINI_API_KEY` / `FINSYNC_AI_API_KEY`, Android API 26+ Keystore | Medium | Tested via live smoke + deterministic mocked/fault-injected adapters (`NFR-R4`) |

---

## 4. Outline of Planned Tests

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Phạm Định Tiểu Long (`24120087`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 4.1 Outline of Test Inclusions

The PA5 test effort includes automated unit, integration, contract, Compose UI, Playwright browser E2E, and manual/scripted system tests mapped directly to the integrated codebase on **`main`**:

1. **Backend Automated Verification (`src/backend/src/test/java/com/finsync/` — 24 Test Suites):**
   - *Account & Auth:* `AccountApiTests`, `AccountMilestone1ApiTests`, `AccountPersistenceTests`, `AccountValidationTests`.
   - *Personal Finance & Math:* `PersonalFinanceApiTests`, `PersonalBalanceMathTests`, `BudgetAndSavingsApiTests`, `BudgetAndSavingsMathTests`, `ExchangeRateMathTests`.
   - *Groups, Splitting & Settlements:* `GroupExpenseApiTests`, `ExpenseSplitCalculatorTests`, `DebtSettlementApiTests`, `DebtSimplificationEngineTests`.
   - *Reports & Notifications:* `ReportApiTests`, `ReportAnalyticsAndExportTests`, `NotificationApiTests`, `NotificationRulesTests`.
   - *Admin Governance:* `AdminApiTests`, `AdminAuditSupportTests`, `AdminBootstrapTests`.
   - *AI Advisory:* `AiAdvisoryApiTests`, `AiAdvisoryEngineTests`.
   - *System Hardening & Boot:* `FinSyncApplicationTests`, `ProductionHardeningApiTests` (OpenAPI spec completeness, 22-table non-custodial schema audit, <2s admin-lock revocation, concurrent wallet transfer/savings lock safety, CORS preflight, admin bootstrap idempotency).
2. **AI Microservice Automated Verification (`src/ai-service/tests/` — 1 Test Suite):**
   - `test_analysis_api.py`: `X-Service-Token` auth, strict Pydantic schema validation rejecting PII/free-text fields, VND/USD precision checks, budget-sum validation, unknown category/goal reference rejection, provider failure handling (`503`), and OpenAPI contract parity.
3. **Admin Web Automated Verification (`src/admin-web/tests/` — Build + 2 Playwright E2E Specs):**
   - TypeScript & Vite production build check (`npm run build`: `tsc --noEmit && vite build`).
   - Playwright E2E suites (`npm run test:e2e`): `admin-pa5.spec.ts` (full admin login, rejection of regular user accounts, user search/lock/unlock, default category CRUD, VND/USD exchange rate updates, operational statistics) and `demo4-rehearsal.spec.ts` (PA5-Demo-4 admin rehearsal workflow).
4. **Android Mobile Automated Verification (`src/mobile/app/src/`):**
   - *19 JVM Unit Test Suites (`src/test/`):* `AccountContractTest`, `AnalyticsTest`, `AuthSessionTest`, `AuthTest`, `FrontendConsistencyTest`, `GroupFinanceTest`, `GroupLedgerPersistenceTest`, `GroupRecordEditsTest`, `LocalBackendPermissionTest`, `LocalProfileTest`, `MonthComparisonTest`, `PeopleTest`, `PersonalFinanceTest`, `ReportsTest`, `ServerSplitTest`, `TransactionHistoryFilterTest`, `TransactionTest`, `WalletTransferTest`, `DashboardTest`.
   - *37 Instrumented Compose UI Test Suites (`src/androidTest/` — 40 files incl. 3 helpers):* Including `AuthFlowTest`, `AuthBackendIntegrationTest`, `ServerGroupIntegrationTest`, `Pa5ServerSmokeTest` (live backend smoke covering budgets/savings/exports/ledger & AI Advisor), `UnifiedPa5LedgerTest`, `WalletFlowTest`, `TransferFlowTest`, `TransactionFlowTest`, `TransactionHistoryTest`, `TransactionValidationTest`, `GroupFlowTest`, `GroupCompletionTest`, `GroupRefinementTest`, `DeviceGroupLedgerTest`, `ReportsFlowTest`, `ReportAnalyticsTest`, `AnalyticsFlowTest`, `ProfileUiTest`, `PeopleUiTest`, `ChromeNavigationTest`, `FinSyncAppTest`, `FinalUiQualityTest`, `TypographyIconReviewTest`, and Soft Liquid / Liquid Metal visual verification suites.
5. **End-to-End, Manual Functional, Non-Functional & Deployment Testing:**
   - PA5 functional test case execution (>=50 reviewed manual cases across >=5 use cases including Personal Wallets/Transactions, Budgets 80%/100%, Groups/Debt, Savings/Reports, **AI Advisor**, and **Admin Web**), plus Spec Kit test case review (`PA/PA5/`).
   - Postman E2E scenario collection, JMeter load/performance test (`NFR-P1..P7`), PostgreSQL `EXPLAIN ANALYZE` for 100k-user pagination, Docker Compose clean install & seeder verification (`scripts/seed-demo.ps1`, `src/admin-web/seed-pa5-demo.ps1`), 2-hour demo rehearsal health probe (`NFR-R1`), backup/restore drill (`NFR-R2`), Chrome/Edge/Firefox Admin Web check (`NFR-C2`), and 5-participant timed usability evaluation (`NFR-U1..U2`).

### 4.2 Outline of Other Candidates for Potential Inclusion

The following test areas are identified as candidates for inclusion if schedule buffer remains during Sprint 5 stabilization:

- **Extended 24-Hour Continuous Soak & Chaos Testing:** Automated container kill/restart loops on `redis` and `ai-service` under sustained background load to further verify connection-pool recovery.
- **Automated Visual Screenshot Diffing (Snapshot Testing):** Automated pixel-level comparison across Android Compose screens (`MetallicVisualTest`, `FinalUiQualityTest`) and Admin Web desktop/tablet viewports.
- **Multi-Device Concurrent Offline Conflict Fuzzing:** Automated parallel mobile emulator sync storms editing overlapping personal transactions (`UC-DL-12`).
- **Additional Dedicated Compose AI Unit/UI Test Isolation Class:** Extracting standalone mocked-repository UI assertions for `ui/reports/AiAdvisorScreen.kt` alongside the live end-to-end assertions already in `Pa5ServerSmokeTest.kt`.

### 4.3 Outline of Test Exclusions

The following test types and areas are **explicitly excluded** from this Test Plan with documented justifications:

| Excluded Test Area | Justification |
|---|---|
| **Real Bank API & Payment Gateway Execution Testing** | Explicitly out of scope per `BR-FIN-01` and PA2 Section 2.2: FinSync is strictly a non-custodial bookkeeping tool that never connects to bank accounts or transfers money. |
| **Obsolete PA4 Raw Bank-SMS / Notification Capture Module Testing** | Removed from `main` in commit `b17c7bb` (`fix(mobile): remove obsolete PA4 bank notification files after merge`); `BankCaptureTest` and `BankCaptureUiTest` are retired alongside those source files. |
| **iOS Mobile Application Testing** | Out of scope per PA2 Section 2.2; FinSync mobile client targets Android (Kotlin / Jetpack Compose, API 26+) only. |
| **High-Concurrency Stress Testing Against Live External LLM Providers** | Excluded due to external API rate limits and cost constraints (`Risk R4`, PA2 Section 2.4). AI concurrency, timeout (30s), invalid-JSON, and `BASIC` fallback behaviors are tested using deterministic mocked/fault-injected providers (`test_analysis_api.py`, `AiAdvisoryApiTests`, `AiAdvisoryEngineTests`), supplemented by low-volume live Gemini/OpenAI smoke checks. |
| **Multi-Item Automated Receipt OCR Testing** | Deferred beyond PA3–PA5 scope per `PA/PA3/report.md` Section A.2; receipt tests cover image attachment upload/validation/download only. |
| **Production Cloud Multi-Region Disaster Recovery Testing** | Not applicable to the local/demo Docker Compose deployment baseline (`PA/PA2/report.md` Section 2.4); failover/recovery testing is scoped to single-host Docker container restarts and PostgreSQL backup/restore verification (`NFR-R2`). |

---

## 5. Test Approach

> *Performed by: Vương Đắc Gia Khiêm (`24120342`), Nguyễn Lê Đức Nhật (`24120403`), Nguyễn Phú Đạt (`24120038`), & Ngô Thái Hòa (`24120051`) | Reviewed by: Phạm Định Tiểu Long (`24120087`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 5.1 Initial Test-Idea Catalogs and Other Reference Sources

Test cases and test data are systematically derived from the following reference sources:

- **PA3 Use-Case Specifications (`REF-04`–`REF-07`):** Every Basic Flow (BF), Alternative Flow (AF), Exception Flow (EF), and shared Data & Logic flow (`C1` Cancel, `C2` Session/Permission Change, `C3` Stale/Concurrent Edit, `C4` Network/Service Failure, `C5` Duplicate Replay).
- **PA5 Requirements & Spec Kit Review (`REF-09`):** Manual refinement and edge-case expansion of generated PA3–PA4 Spec Kit test cases into >=50 reviewed functional cases (`PA/PA5/PA5-2026.md`).
- **Business Rule & Invariant Catalog:** `BR-FIN-01..03`, `BR-SEC-01..02`, `BR-AI-01..09`, and financial boundary conditions (0 VND, negative amounts, overflow, VND decimal rejection, unequal split remainders, settlement > outstanding debt, circular debts A→B→C→A).
- **Non-Functional Requirement Catalog (`REF-02`, `REF-03`):** Measurable acceptance targets `NFR-P1..P7`, `NFR-S1..S9`, `NFR-R1..R8`, `NFR-U1..U6`, `NFR-C1..C4`, `NFR-M1..M6`.
- **OpenAPI 3 Specifications (`REF-09` & live `/v3/api-docs`) and Frontend Handoffs (`src/admin-web/PA5-FRONTEND-HANDOFF.md`, `src/mobile/FRONTEND_STATUS.md`):** Request/response schemas, HTTP status codes (`200`, `201`, `400`, `401`, `403`, `404`, `409`, `429`, `503`), and validation error payloads.
- **OWASP Top 10 Security Checklist (`REF-02` Section 6.7):** Broken Access Control (IDOR across users/groups/admin routes), Cryptographic Failures, Injection (SQLi/XSS), Insecure Design, Security Misconfiguration (CORS, exposed secrets).

### 5.2 Testing Techniques and Types

#### 5.2.1 Data and Database Integrity Testing

Databases (`PostgreSQL 16`), Flyway migrations (`V1..V10`), and domain persistence processes are verified independently of the client UIs to detect schema drift, precision errors, constraint violations, or race conditions.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Exercise JPA repositories, Flyway DDL migrations, transactional boundaries, and monetary calculation engines directly against PostgreSQL 16 (and Redis 7) to verify data integrity, exact arithmetic, non-custodial schema compliance, and concurrency safety. |
| **Technique** | - Run Flyway migrations `V1` through `V10` on a clean database and verify all 22 tables, foreign keys, unique constraints, and indexes exist without prohibited banking-credential columns (`ProductionHardeningApiTests`).<br>- Seed valid and invalid monetary amounts (VND fractional decimals, negative splits, sum mismatches, excessive settlements) via repository/service tests.<br>- Execute parallel threads transferring funds and allocating savings from the same wallet simultaneously to verify row locking prevents negative/overdrawn balances.<br>- Verify historical exchange-rate snapshots remain immutable when `exchange_rates` is updated (`V10`, `NFR-R8`). |
| **Oracles** | - Automated JUnit assertions on entity state, SQL row counts, zero-sum group ledger invariants (`sum(net_balances) == 0`), exact split totals (`sum(shares) == expense.amount`), and expected database constraint / optimistic-locking exceptions.<br>- Direct `psql` schema and row inspection after migration and seed scripts. |
| **Required Tools** | - Maven Surefire + JUnit 5 + Spring Boot Test (`spring-boot-starter-data-jpa-test`, `spring-boot-starter-flyway-test`).<br>- PostgreSQL 16 (`postgres:16-alpine`) & `psql` SQL CLI.<br>- `scripts/seed-demo.ps1` and `src/admin-web/seed-pa5-demo.ps1` data seeders. |
| **Success Criteria** | - 100% pass rate on `AccountPersistenceTests`, `PersonalBalanceMathTests`, `ExpenseSplitCalculatorTests`, `DebtSimplificationEngineTests`, `BudgetAndSavingsMathTests`, `ExchangeRateMathTests`, and schema/concurrency checks in `ProductionHardeningApiTests`.<br>- Zero silent data corruption, zero rounding drift, and zero negative wallet overdraws under concurrent writes. |
| **Special Considerations** | - Integration tests must run against an isolated test database (never shared with demo data) and reset state cleanly between runs.<br>- Both VND (scale 0) and USD (scale 2) datasets must be included in every financial math suite (`NFR-M6`). |

#### 5.2.2 Function Testing

Function testing verifies every business capability traceable to the 32 PA3 use cases across REST APIs, the Python AI microservice, the React Admin Web portal, and the Android application using black-box valid, boundary, and invalid inputs.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Exercise end-to-end functionality — navigation, data entry, validation, calculations, state transitions, notifications, admin moderation, and retrieval — for all 11 functional groups plus the AI Financial Advisor. |
| **Technique** | - Execute Basic, Alternative, and Exception flows for every use case (`UC-CLI-01..12`, `UC-ACC-01..02`, `UC-ADM-01..04`, `UC-AI-01..06`, `UC-DL-02..14`) via automated API/UI/Playwright suites, manual PA5 test cases (>=50 reviewed TCs), and Postman E2E scripts.<br>- Verify valid inputs produce expected ledger updates, HTTP `200/201` responses, and UI state updates across Mobile (`Pa5ServerSmokeTest`, `UnifiedPa5LedgerTest`) and Admin Web (`admin-pa5.spec.ts`, `demo4-rehearsal.spec.ts`).<br>- Verify invalid inputs (empty fields, zero/negative amounts, invalid currency, unauthorized group edits, sum != 100% split, expired invite codes) return structured `400/403/404/409` messages without mutating state.<br>- Verify AI Advisor outputs (`POST /api/v1/ai/analyses` & `POST /api/v1/ai/analyses/{id}/apply`) never modify budgets before explicit user confirmation (`BR-AI-08`). |
| **Oracles** | - Self-verifying JUnit/MockMvc assertions (`*ApiTests.java`), `pytest` FastAPI `TestClient` assertions (`test_analysis_api.py`), Playwright browser assertions (`admin-pa5.spec.ts`), Android Compose assertions (`*FlowTest.kt`, `Pa5ServerSmokeTest`), and manual PA5 Test Report comparing actual outputs against PA3 use-case postconditions. |
| **Required Tools** | - Spring Boot WebMvc/Integration Tests (24 backend suites).<br>- `pytest` + `httpx` (`src/ai-service/tests/test_analysis_api.py`).<br>- Playwright Test (`@playwright/test`, 2 Admin Web E2E suites).<br>- Gradle + JUnit 4 + Compose UI Test (`19` JVM + `37` instrumented Android test classes).<br>- Postman (E2E API suites). |
| **Success Criteria** | - 100% of planned functional test cases (automated + >=50 manual PA5 cases covering all core & AI/Admin flows) executed.<br>- 100% pass rate on automated regression suites and Critical/High priority flows with zero open Blocker/Critical (`P0`/`P1`) functional defects. |
| **Special Considerations** | - Admin governance flows (`UC-ADM-01..04`) are verified both at the REST layer (`AdminApiTests`) and through the live React UI (`admin-pa5.spec.ts`, `demo4-rehearsal.spec.ts`).<br>- Group debt settlement tests must explicitly verify non-custodial disclaimers and recipient-only confirmation (`BR-FIN-02`). |

#### 5.2.3 Business Cycle Testing

Business cycle testing emulates FinSync's time-sensitive, periodic, and multi-step financial lifecycles across daily, weekly, and monthly horizons.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Exercise time-bound rules, scheduled jobs, expiring tokens/windows, and recurring monthly cycles to verify accurate state transitions across elapsed time. |
| **Technique** | - Simulate multi-month history (1 month for "Limited history" label vs. >=3 months for 3-month baseline) and trigger monthly AI analysis (`UC-AI-01`, `UC-AI-02`, `BR-AI-01`).<br>- Test daily AI quota boundary: execute 5 on-demand generation requests within one day (succeed), verify 6th request is rejected (`429`), then advance clock / next day and verify quota resets (`BR-AI-06`).<br>- Test short-lived windows: 7-second Transaction Undo window before and after expiry (`UC-CLI-07`), 15-minute password-reset token expiry and single-use invalidation (`NFR-S9`), 15-minute/60-minute JWT access expiry and 7-day refresh rotation (`NFR-S3`).<br>- Simulate weekly/monthly budget cycle crossings at <80%, >=80%, and >=100% thresholds (`UC-CLI-08`, `UC-DL-14`) ensuring deduplicated alert delivery (`NotificationRulesTests`).<br>- Simulate a 24-hour offline mobile usage cycle with 100 queued personal changes followed by reconnection and sync (`NFR-R5`). |
| **Oracles** | - Injectable `Clock` / controlled timestamp fixtures in unit and integration tests asserting exact expiry boundaries, deduplicated notification records, and correctly labeled `"Limited history"` / `"AI"` / `"BASIC"` analysis history entries. |
| **Required Tools** | - JUnit 5 & Mockito / Spring Boot Test with controlled timestamps (`AiAdvisoryEngineTests`, `NotificationRulesTests`, `AccountApiTests`).<br>- Android JVM/Instrumented clock-controlled tests (`TransactionTest`, `AuthSessionTest`).<br>- `scripts/seed-demo.ps1` multi-month dataset generator. |
| **Success Criteria** | - All time-sensitive expirations, monthly rollovers, daily rate limits, and 24-hour offline queue cycles execute without premature expiration, duplicate alerts, or lost entries. |
| **Special Considerations** | - Timezone boundaries (Vietnam `Asia/Ho_Chi_Minh` UTC+7 vs. UTC) must be verified around month-end rollover (e.g., 23:30 UTC+7 on the last day of the month) so transactions land in the expected calendar month. |

#### 5.2.4 User Interface Testing

UI testing verifies user interaction, navigation consistency, visual fidelity against PA3 prototypes, and accessibility standards across **both** the Android Jetpack Compose mobile client (`src/mobile`) and the React Admin Web portal (`src/admin-web`).

| Attribute | Specification |
|---|---|
| **Technique Objective** | Verify navigation flows, input validation feedback, Soft Liquid / Pearl Chrome mobile components, Admin Web console tables/modals, readability at 150% mobile font scale, touch-target sizes, bilingual labels, and usability task timings. |
| **Technique** | - **Android Mobile (`src/mobile`):** Execute all 37 Compose instrumentation suites covering bottom dock navigation (`ChromeNavigationTest`, `LiquidMetalDockTest`), dashboard/wallets (`SoftLiquidOverviewTest`, `WalletFlowTest`, `TransferFlowTest`), transactions (`TransactionFlowTest`, `TransactionValidationTest`, `UnifiedPa5LedgerTest`), groups (`GroupFlowTest`, `GroupCompletionTest`), reports & AI Advisor (`ReportsFlowTest`, `ReportAnalyticsTest`, `LiquidMetalReportsTest`, `Pa5ServerSmokeTest`), profile (`ProfileUiTest`), and visual accessibility (`FinalUiQualityTest`, `TypographyIconReviewTest`).<br>- **Admin Web (`src/admin-web`):** Execute Playwright E2E tests (`admin-pa5.spec.ts`, `demo4-rehearsal.spec.ts`) covering admin login, dashboard KPIs, user registry filtering/pagination, account lock/unlock modals, global category create/edit/archive/restore, and exchange-rate updates (`Chrome`, `Edge`, `Firefox`).<br>- Inspect Android screens under **150% font scale** and verify primary interactive controls meet **>=48 dp** touch targets (`NFR-U3`), privacy masking (`••••`), currency suffixes (`VND`/`USD`), budget/goal progress percentages, and distinct status indicators (`NFR-U4`, `NFR-U5`).<br>- Conduct timed manual usability trials with 5 first-time participants (`NFR-U1`: first transaction <=3 min; `NFR-U2`: basic expense <=30s online & offline). |
| **Oracles** | - Compose semantics assertions (`assertIsDisplayed`, `assertHasClickAction`, test tags) and Playwright DOM/locator assertions (`expect(locator).toBeVisible()`).<br>- Manual UI checklist and recorded timing sheet for `NFR-U1` and `NFR-U2` (>=4 of 5 participants meeting target). |
| **Required Tools** | - Android Studio / Gradle `:app:connectedDebugAndroidTest` (`androidx.compose.ui:ui-test-junit4`, `AndroidJUnitRunner`).<br>- Playwright (`@playwright/test` `^1.58.0`) with Chromium/Edge/Firefox browsers.<br>- Android Emulators (API 26 & API 37) and physical Android device. |
| **Success Criteria** | - 100% pass rate across Android Compose instrumentation suites and Admin Web Playwright E2E suites.<br>- Zero clipped action buttons at 150% mobile font scale; zero layout breakages on supported desktop browsers; >=4/5 participants pass `NFR-U1` and `NFR-U2`. |
| **Special Considerations** | - Disable emulator system animations and use `TestKeyboard.kt` + `waitForIdle()` to avoid Compose focus/keyboard flakiness.<br>- Playwright `playwright.config.ts` requires explicit `FINSYNC_API_PROXY` pointing to a dedicated QA backend when running against live backend credentials. |

#### 5.2.5 Performance Profiling

Performance profiling measures response times and client rendering latency under normal and worst-case functional conditions to verify `NFR-P1`, `NFR-P2`, `NFR-P4`, `NFR-P5`, `NFR-P6`, and `NFR-P7`.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Measure and verify API latency, mobile screen warm-load time, debt-simplification computation time, AI response/timeout bounds, offline sync duration, and paginated admin query speed. |
| **Technique** | - Measure p95 latency of core non-AI REST endpoints (wallets, transactions, budgets, groups, reports, admin) under single-user and nominal concurrent workload (`NFR-P1`: target <=200 ms normal / <500 ms under NFR-P3 load).<br>- Execute 20 warm-load trials of the Android Overview Dashboard and first 50 transactions page (`NFR-P2`: <2s in >=19/20 trials).<br>- Benchmark `DebtSimplificationEngine` on a 20-member, 500-expense group (`NFR-P5`: <2s).<br>- Time end-to-end AI analysis generation with live/simulated LLM and verify hard timeout/fallback <=30s (`NFR-P4`; mobile `AccountHttp` AI read timeout = 35s).<br>- Time synchronization of 100 queued personal transactions (`NFR-P6`: <=30s).<br>- Run PostgreSQL `EXPLAIN ANALYZE` on paginated admin user search over 100,000 rows (`NFR-P7`: <=500 ms). |
| **Oracles** | - JMeter percentile latency reports (p50/p95/p99), JUnit benchmark timers, Android Logcat/Macrobenchmark warm-load timestamps, and PostgreSQL `EXPLAIN ANALYZE` execution times. |
| **Required Tools** | - Apache JMeter, PostgreSQL `EXPLAIN ANALYZE`, Spring Boot Actuator (`/actuator/metrics`), Android Profiler / `adb logcat`, JUnit timing tests. |
| **Success Criteria** | - All measurable thresholds met: `NFR-P1` (p95 <=200 ms nominal / <500 ms load), `NFR-P2` (<2s in >=19/20 trials), `NFR-P4` (<=30s), `NFR-P5` (<2s), `NFR-P6` (<=30s), `NFR-P7` (<=500 ms). |
| **Special Considerations** | - Profiling must run on the defined baseline host (>=2 vCPU, 4 GiB RAM) with a seeded dataset (100 users x 100 transactions) and record exact hardware/network specs (`PA/PA2/report.md` Section 6). |

#### 5.2.6 Load Testing

Load testing evaluates system stability and response times under the expected concurrent user load defined in `NFR-P3`.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Verify the Spring Boot backend, PostgreSQL 16, and Redis 7 sustain peak expected user load without breaching latency or error-rate thresholds. |
| **Technique** | - Configure a JMeter thread group simulating **100 concurrent authenticated users** over **10 minutes**, issuing **1 non-AI request every 2 seconds** (~50 req/s steady load).<br>- Apply the PA2 specified request mix: **70% reads** (dashboard overview, transaction history, group balances, budgets, reports) and **30% personal transaction writes** (create/edit/delete personal transactions).<br>- Include ramp-up (60s), sustained peak (10 min), and ramp-down phases; monitor JVM heap, HikariCP connection pool, PostgreSQL active locks, and Redis memory. |
| **Oracles** | - JMeter aggregate report confirming p95 latency <500 ms (`NFR-P1`), unexpected HTTP 5xx/network error rate **<1%** (`NFR-P3`), and zero container OOM/restarts in `docker stats`. Expected validation/authorization rejections (`400`/`403`) are tallied separately. |
| **Required Tools** | - Apache JMeter (CLI non-GUI mode), Docker Stats, Spring Boot Actuator, PostgreSQL `pg_stat_activity`. |
| **Success Criteria** | - Sustained 10-minute run at 100 concurrent users completes with <1% unexpected errors, p95 <500 ms, and stable memory/connection pools with no leak after ramp-down. |
| **Special Considerations** | - Run against a dedicated local/staging Docker host without competing IDE/emulator workloads; pre-seed 100 valid user accounts and bearer tokens prior to measurement. |

#### 5.2.7 Stress Testing

Stress testing pushes FinSync beyond normal operational limits and introduces resource contention to verify graceful failure modes and zero financial corruption.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Identify system breaking points and verify data integrity under resource exhaustion, high write contention on identical accounts, and burst rate-limit floods. |
| **Technique** | - **Account Contention:** Spawn concurrent requests debiting/transferring from the exact same wallet and allocating to savings goals simultaneously (`ProductionHardeningApiTests.concurrentTransfersAndSavingsAllocationsNeverOverdrawWallet`).<br>- **Rate-Limit Burst:** Send >5 rapid concurrent `POST /api/v1/ai/analyses` requests for one user and >5 failed admin logins within 5 minutes to verify atomic throttling (`429`) without duplicate AI rows.<br>- **Resource Constraints:** Constrain Docker container memory/CPU (`--memory=512m` on backend/ai-service) and ramp load beyond 150–200 virtual users until degradation occurs; verify Redis `noeviction` policy behavior and clean HTTP `503`/`429` error responses rather than corrupted DB writes. |
| **Oracles** | - Post-stress database invariant checks: zero negative wallet balances, zero orphaned ledger entries, zero partial transfers, and controlled HTTP status codes (`409`/`429`/`503`). |
| **Required Tools** | - JUnit concurrent executor tests, Apache JMeter stress profile, Docker resource limit flags (`mem_limit`, `cpus`), `psql` integrity queries. |
| **Success Criteria** | - System recovers cleanly once stress subsides; database passes all financial consistency checks with zero overdraws or duplicate transactions. |
| **Special Considerations** | - Stress runs are executed in an isolated environment and followed by full database verification and environment reset. |

#### 5.2.8 Volume Testing

Volume testing verifies query correctness, pagination, export generation, and client buffer limits against large accumulated datasets.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Confirm FinSync operates accurately and within acceptable latency when database tables and payloads reach target upper-bound volumes. |
| **Technique** | - Populate PostgreSQL with baseline and upper-bound datasets: **100,000 rows in `users`** (`NFR-P7`), **10,000+ personal transactions** (100 users x 100 txns), and **groups with 20 members and 500 shared expenses** (`NFR-P5`).<br>- Execute paginated transaction history queries, monthly category/trend reports, CSV/PDF report exports (`ReportAnalyticsAndExportTests`), and Admin Web user search/pagination.<br>- Verify mobile `AccountHttp.kt` response size cap (`2,097,152` bytes for `groups`, `categories`, and `ai/` paths; `65,536` bytes for compact endpoints) safely handles large responses without `OutOfMemoryError`. |
| **Oracles** | - Exact row-count and aggregate-sum parity between API report outputs and direct SQL `SUM()`/`COUNT()` queries.<br>- Exported CSV/PDF files open cleanly and contain complete non-truncated records; latency meets `NFR-P5` (<2s) and `NFR-P7` (<=500 ms). |
| **Required Tools** | - SQL bulk-generation script / `scripts/seed-demo.ps1`, PostgreSQL `psql`, JMeter / Postman, Spring Boot Test (`ReportAnalyticsAndExportTests`), Android Memory Profiler. |
| **Success Criteria** | - Accurate pagination, report totals, and exports across full volume datasets with zero timeouts, memory leaks, or truncation errors. |
| **Special Considerations** | - Separate volume test database container (`demo_postgres_data` kept clean for demo). |

#### 5.2.9 Security and Access Control Testing

Security testing validates authentication, authorization, privacy of AI prompts, input sanitization, secret isolation, and local mobile/browser storage protection against `NFR-S1..S9`, `BR-SEC-01..02`, and OWASP Top 10.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Verify that every actor (`ROLE_USER` on Mobile, `ROLE_ADMIN` on Admin Web) can access only authorized data and endpoints, secrets/PII are never leaked, and hostile inputs are rejected safely. |
| **Technique** | - **Authentication & Token Lifecycle (`NFR-S1`, `NFR-S3`, `NFR-S9`):** Verify BCrypt hashes (work factor >=10) in DB, reject tampered/expired JWTs (`401`), verify logout invalidates refresh + active access token via Redis blacklist, and verify password-reset tokens expire in 15 min, are single-use, and never enumerate unknown emails.<br>- **RBAC & IDOR Negative Suite (`NFR-S4`, `BR-SEC-01..02`):** Attempt `ROLE_USER` login in Admin Web (`admin-pa5.spec.ts` checks ordinary user rejection) and API calls to `/api/v1/admin/**` (expect `403`); attempt User A reading/modifying User B's wallets, transactions, budgets, or non-member group (expect `403`/`404`); attempt Group Owner confirming a settlement meant for another recipient (expect `403`); lock user via Admin Web / API and verify active mobile JWT is rejected within **<2 seconds** (`ProductionHardeningApiTests`).<br>- **AI Privacy & Internal Auth (`BR-AI-03`, `NFR-S7`):** Call `ai-service` `/internal/v1/analyses` without/with wrong `X-Service-Token` (expect `401`/`403`); send payloads containing `email`, `name`, `note`, or `phoneNumber` (expect `422` strict rejection in `test_analysis_api.py`); inspect outbound backend payloads (`AiAdvisoryEngineTests`) for zero PII.<br>- **Input Validation, CORS & Build Secret Hygiene (`NFR-S5`, `NFR-S6`, `NFR-S8`):** Test SQLi/XSS payloads, invalid file MIME types, disallowed CORS origins (`ProductionHardeningApiTests`), verify `src/admin-web` `dist/` exposes zero `.env` / bootstrap admin secrets (`src/admin-web/README.md`), verify secret permissions (`chmod 700/400` in `/run/finsync/`), and verify Android Keystore cache wipe on logout. |
| **Oracles** | - Automated assertions on HTTP `401`/`403`/`400`/`422`, Playwright assertions rejecting non-admin sessions, zero sensitive strings in logs/AI requests/built frontend bundles/git tree, and verified Redis blacklist revocation timing (<2s). |
| **Required Tools** | - Spring Security Test (`AccountApiTests`, `AdminApiTests`, `ProductionHardeningApiTests`, `LocalBackendPermissionTest`).<br>- `pytest` (`src/ai-service/tests/test_analysis_api.py`).<br>- Playwright (`src/admin-web/tests/admin-pa5.spec.ts`).<br>- Postman negative-security collection, OWASP Top 10 checklist, `git grep` secret scanner. |
| **Success Criteria** | - 100% pass rate on all security, RBAC, IDOR, AI-privacy, and CORS test cases; zero exposed secrets in repository, Admin Web `dist/`, or server logs. |
| **Special Considerations** | - Local development allows HTTP on loopback (`127.0.0.1` / `10.0.2.2`) with isolated test data; deployed environments must enforce HTTPS TLS 1.2+ (`NFR-S2`). |

#### 5.2.10 Failover and Recovery Testing

Failover and recovery testing ensures FinSync degrades gracefully during external AI outages, network drops, container crashes, or database restoration drills without losing or corrupting financial data.

| Attribute | Specification |
|---|---|
| **Technique Objective** | Verify fault tolerance, transactional rollback, idempotent replay, offline persistence across crashes, and PostgreSQL backup/restore recovery (`NFR-R1..R8`). |
| **Technique** | - **AI Outage & Timeout Recovery (`BR-AI-05`, `NFR-R4`):** Stop `ai-service` container or inject >30s delay / malformed JSON from mock LLM; verify backend retries once, falls back to `BASIC` rule-based analysis, displays fallback banner in `AiAdvisorScreen`, and leaves all user budgets/wallets unchanged.<br>- **Database Backup & Restore Drill (`NFR-R2`):** Take a `pg_dump` backup of seeded PostgreSQL 16 database, drop/spin up a separate clean PostgreSQL instance, restore backup, verify completion within **30 minutes** and 100% row parity.<br>- **Offline Crash & Idempotent Replay (`NFR-R5`, `NFR-R6`):** Disconnect network on Android emulator, queue 100 personal edits, force-stop and relaunch app, confirm zero lost entries; replay queued operations 3x and verify zero duplicate transactions; simulate conflicting edits from 2 sessions and verify both versions are retained for user resolution.<br>- **Settlement & Container Failure (`NFR-R7`, `NFR-R1`):** Inject failure mid-settlement and verify atomic rollback; restart `redis` and `backend` containers during a 2-hour rehearsal probing `/actuator/health` and `/health` every minute (target >=95% pass). |
| **Oracles** | - Verified `BASIC` fallback JSON & UI banner; `pg_dump`/`pg_restore` checksum and row counts; zero duplicate rows after 3x replay; >=95% uptime on 1-minute rehearsal probe log. |
| **Required Tools** | - Docker Compose (`docker stop/start/restart`), `pg_dump` / `pg_restore`, mock HTTP fault injector in `pytest`/`MockMvc`, Android Emulator Airplane Mode & `adb shell am force-stop`, rehearsal health-probe script. |
| **Success Criteria** | - AI outage never blocks core finance features; DB restore completes <=30 min with zero data loss; 24h offline restart retains 100% of queued items; 2-hour rehearsal achieves >=95% healthy probes. |
| **Special Considerations** | - Perform destructive container/DB failure tests only on disposable test volumes (`docker compose -p finsync-test ...`), never against the rehearsal demo volume. |

#### 5.2.11 Configuration Testing

Configuration testing verifies FinSync operates correctly across supported Android API levels, Desktop Web browsers (`NFR-C2`), AI provider configurations, secret overrides, network profiles, and locale/accessibility settings (`NFR-C1..C4`).

| Attribute | Specification |
|---|---|
| **Technique Objective** | Confirm FinSync behaves predictably across all supported client OS versions, web browsers, server environment variable combinations, and accessibility/localization configurations. |
| **Technique** | - **Android Compatibility (`NFR-C1`):** Install and execute core personal, group, and AI flows on **Android 8.0 (API 26)** minimum-supported emulator and **Android 10+ / API 37** target emulator.<br>- **Admin Web Cross-Browser Compatibility (`NFR-C2`):** Execute `src/admin-web` smoke & `admin-pa5.spec.ts` workflows across the latest two stable versions of **Chrome**, **Microsoft Edge** (default `playwright.config.ts` `channel: 'msedge'`), and **Firefox**.<br>- **AI Provider & Secret Configurations:** Boot `docker-compose.yml` under four profiles: (1) empty LLM keys (forced `BASIC` fallback), (2) `GEMINI_API_KEY` + `GEMINI_MODEL`, (3) `FINSYNC_AI_PROVIDER_URL` + `FINSYNC_AI_API_KEY` + `FINSYNC_AI_MODEL`, and (4) auto-generated `/run/finsync/AI_SERVICE_TOKEN` vs. explicit `.env` override.<br>- **CORS & Proxy Config:** Test `CORS_ALLOWED_ORIGINS` (`localhost:5173`, `localhost:3000`), `FINSYNC_API_PROXY` on Admin Web (`127.0.0.1:5173`), and `FINSYNC_BOOTSTRAP_ADMIN_EMAIL` idempotent startup.<br>- **Client Preferences:** Toggle Vietnamese/English labels, VND/USD currency display, 150% font scaling, and Light/Dark themes. |
| **Oracles** | - Successful boot health checks (`/actuator/health` = `UP`, `/health` = `ok`), passing Android instrumentation suites on API 26 and API 37, passing Playwright tests on Edge/Chrome/Firefox, and verified CORS/provider logs. |
| **Required Tools** | - Android SDK Emulator Manager (API 26 & API 37 AVDs), Playwright Multi-Browser Runner, Docker Compose with `.env` test profiles, `curl` / Postman. |
| **Success Criteria** | - Zero crashes or broken layouts on API 26, API 37, Chrome, Edge, and Firefox; all AI/secret/proxy configuration profiles initialize and route as documented. |
| **Special Considerations** | - Ensure `finsync.authBaseUrl` Gradle property correctly maps emulator loopback (`http://10.0.2.2:8080`) for debug builds and omits cleartext defaults in release builds. |

#### 5.2.12 Installation Testing

Installation testing validates clean first-time deployment, schema upgrades, idempotent data seeding, Admin Web production packaging, and Android APK installation/upgrade paths (`NFR-C3`, `NFR-M4`).

| Attribute | Specification |
|---|---|
| **Technique Objective** | Ensure the server stack, Admin Web build, and Android application install, upgrade, and initialize cleanly with reproducible commands on fresh and existing environments. |
| **Technique** | - **Clean Docker Stack Install:** Run `docker compose down -v && docker compose up --build -d --wait` on a clean environment; verify `init-secrets` generates `DB_PASSWORD`, `JWT_SECRET`, and `AI_SERVICE_TOKEN` with `chmod 700/400` (`uid 10001`), Flyway applies `V1`–`V10`, and all healthchecks pass.<br>- **Database Upgrade Path (`NFR-M4`):** Start from a previous build schema (`V1`–`V9`) with existing records, upgrade to `V10` (`V10__create_exchange_rates_table.sql`), and verify zero data loss.<br>- **Admin Web Clean Install & Production Bundle:** Inside `src/admin-web`, run `npm ci && npm run build` (`vite build`) verifying static `dist/` builds cleanly and serves via `npm run preview` / reverse proxy.<br>- **Demo Seeder Idempotency:** Execute `scripts/seed-demo.ps1` and `src/admin-web/seed-pa5-demo.ps1` twice consecutively and verify idempotent execution without duplicate groups/wallets.<br>- **Android APK Install & Upgrade:** Install debug APK via `adb install` on a fresh emulator and upgrade over an existing installation (`adb install -r`) verifying preserved local state. |
| **Oracles** | - Zero exit codes (`0`) across Docker Compose, Flyway, `npm ci && npm run build`, `seed-demo.ps1`, and Gradle/ADB install commands; smoke-test login + overview + admin portal + AI analysis passes immediately post-install. |
| **Required Tools** | - Docker Engine & Docker Compose, Node.js `22.12+` & `npm`, PowerShell 7 (`pwsh`), Gradle Wrapper (`./gradlew`), Android `adb`. |
| **Success Criteria** | - Clean install and upgrade procedures complete reproducibly following `README.md` and `src/admin-web/README.md` with zero manual DB edits required. |
| **Special Considerations** | - Verify disk-space/permission error handling when Docker secret mounts or storage directories are read-only. |

---

## 6. Entry and Exit Criteria

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Phạm Định Tiểu Long (`24120087`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 6.1 Test Plan

#### 6.1.1 Test Plan Entry Criteria
- PA3 Use-Case Specifications (`UC-CLI-01..12`, `UC-ACC-01..02`, `UC-ADM-01..04`, `UC-AI-01..06`, `UC-DL-02..14`), NFR targets, PA4 SAD architecture, and PA5 assignment requirements (`PA/PA5/PA5-2026.md`) are baselined on `documentation`.
- Source code for `src/backend`, `src/ai-service`, `src/admin-web`, and `src/mobile` compiles cleanly on **`main`** (`10a26af`) with all OpenAPI contracts synced.
- Test environment prerequisites (Docker Compose stack, PostgreSQL 16, Redis 7, Node 22.12+ / Playwright, Android API 26 & API 37 emulators, `scripts/seed-demo.ps1`) are provisioned and verified by the QA/DevOps Lead.
- This Test Plan is reviewed and approved by the Project Manager and QA Lead.

#### 6.1.2 Test Plan Exit Criteria
- **100%** of planned automated test suites executed: 24 Backend JUnit suites, `src/ai-service/tests/test_analysis_api.py`, `src/admin-web` build + 2 Playwright E2E specs, 19 Mobile JVM unit suites, and target Android Compose instrumentation suites (`Pa5ServerSmokeTest`, `UnifiedPa5LedgerTest`, flow & quality suites).
- **100%** of reviewed PA5 manual functional test cases (>=50 cases across >=5 use cases, including AI Advisor and Spec Kit review revisions) executed and logged with evidence in `PA/PA5/testing/test-report/`.
- **>=70% line coverage** verified on backend financial services (splitting, settlement, refunds, currency conversion, budgets) per `NFR-M1`.
- **Zero (0) open Blocker (`P0`) or Critical (`P1`) defects**, including zero open financial-math, security/RBAC, or PII-leak defects. All fixed bugs remain recorded in the Bug Report per `PA/PA5/README.md`, and any remaining Minor (`P3`) defects carry agreed workarounds.
- Non-functional verification evidence completed for performance/load (`NFR-P1..P7`), security (`NFR-S1..S9`), backup/restore (`NFR-R2`), 2-hour rehearsal (`NFR-R1`), cross-browser compatibility (`NFR-C2`), and usability (`NFR-U1..U2`).
- Test Evaluation Summary signed off by PM, QA Lead, and Engineering Leads.

#### 6.1.3 Suspension and Resumption Criteria
- **Suspension Triggers:**
  - Any container in `docker-compose.yml` fails healthcheck or crashes continuously during smoke testing.
  - Flyway migration (`V1..V10`) fails or corrupts test schema on clean boot, or `src/admin-web` fails `tsc --noEmit && vite build`.
  - A Blocker (`P0`) defect in authentication, database connectivity, or core ledger prevents execution of >=25% of planned test cases.
  - Critical security vulnerability discovered (e.g., PII leaked to external LLM or RBAC bypass on `/api/v1/admin/**` or Admin Web).
- **Resumption Criteria:**
  - Root cause resolved, peer-reviewed, merged into `main`, and unit/regression test added for the defect.
  - Clean Docker build, Admin Web build, and Smoke Test Suite pass 100% before resuming full test cycle execution.

### 6.2 Test Cycles

#### 6.2.1 Test Cycle Entry Criteria
- Candidate build on `main` is verified with passing local/CI compilation (`mvn test-compile`, `pytest`, `npm --prefix src/admin-web run build`, `./gradlew :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin`).
- Smoke Test Suite (container health, auth login, wallet/transaction create, Admin Web login, AI `/health`) passes 100%.
- Jira release notes list all features and bug fixes included in the cycle.

#### 6.2.2 Test Cycle Exit Criteria
- All planned test cases for the cycle (new features + targeted regression) have been executed and logged.
- All defects found during the cycle are logged in Jira and the PA5 Bug Report with reproduction steps, logs/screenshots, and assigned severity/owner.
- No regressions introduced into previously passing core flows (Auth, Wallets, Personal Transactions, Group Splitting/Settlement, Admin Web, AI Advisor).

#### 6.2.3 Test Cycle Abnormal Termination
- A test cycle is terminated early if build instability blocks >30% of test execution, if an unplanned breaking schema/API contract change is merged mid-cycle, or if the team formally decides to replace the build candidate with an urgent hotfix build. All completed test evidence is archived before starting the next cycle.

---

## 7. Deliverables

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Phạm Định Tiểu Long (`24120087`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

Per `PA/PA5/README.md`, submission testing deliverables and evidence are stored on the **`documentation`** branch under `PA/PA5/` and exported to PDF alongside source Markdown.

### 7.1 Test Evaluation Summaries

Produced at the close of Build 3 (Release Candidate) and Final Build by the QA Lead (Vương Đắc Gia Khiêm) under `PA/PA5/testing/test-report/` and `PA/PA5/report.md` (Sections A.4–A.6). Each summary contains: tested `main` commit SHA, test execution totals (planned/executed/passed/failed/blocked), NFR verification outcomes, open & fixed defect summary by severity, residual risk assessment, and Go/No-Go release recommendation.

### 7.2 Reporting on Test Coverage

Generated at each test cycle end using:
- **Backend Code Coverage:** JaCoCo / Maven Surefire reports verifying **>=70% line coverage** on backend financial services (`NFR-M1`).
- **AI Service Coverage:** `pytest` pass/fail output covering `app/main.py` and `app/schemas.py`.
- **Admin Web E2E Coverage:** Vite/TypeScript build output and Playwright HTML report for `admin-pa5.spec.ts` and `demo4-rehearsal.spec.ts`.
- **Android Test Reports:** Gradle HTML/XML unit and instrumentation test reports (`app/build/reports/tests/`, `app/build/reports/androidTests/`).
- **Functional Requirement & Use-Case Coverage:** Percentage of the 32 use cases and 37 NFRs linked to passing test evidence in the Traceability Matrix (Section 7.6.4).

### 7.3 Perceived Quality Reports

Compiled during Sprint 5 Review and Usability Testing, combining:
- Defect arrival vs. resolution trend across Builds 1–3 and Final Build (exported from Jira into the PA5 Bug Report — keeping all fixed bugs recorded per `PA/PA5/README.md`).
- Defect density by subsystem (Backend vs. AI Service vs. Admin Web vs. Mobile Android) and severity distribution (`P0`–`P3`).
- Usability trial findings from the 5 first-time participant sessions (`NFR-U1`, `NFR-U2`) and visual quality audits (`FinalUiQualityTest`, Admin Web browser review).

### 7.4 Incident Logs and Change Requests

All defects, test failures, and scope change requests are logged in **Jira** (project board established in PA1/PA2) using the **To Do → In Progress → Done** workflow, synchronized with `PA/PA5/report.md` Section A.5 and shared `Changes.md` for specification updates. Each incident record includes: Bug/Jira ID, Linked Test Case ID, Commit SHA on `main`, Affected Module & UC/NFR ID, Severity (`P0` Blocker / `P1` Critical / `P2` Major / `P3` Minor), Reproduction Steps, Actual vs. Expected Result, Screenshots (`PA/PA5/screenshots/bugs/`), Status, and Verification Retest outcome.

### 7.5 Smoke Test Suite and Supporting Test Scripts

A fast (<5 minute) automated and scripted Smoke Test Suite validates every candidate build on `main` before full regression:
1. **Infrastructure Health:** `docker compose up --build -d --wait` verifying `postgres`, `redis`, `backend` (`/actuator/health` = `UP`), and `ai-service` (`/health` = `ok`).
2. **Demo Data Provisioning:** `scripts/seed-demo.ps1` and `src/admin-web/seed-pa5-demo.ps1` seeding primary/peer users, wallets, transactions, budgets, groups, settlements, and admin bootstrap data.
3. **Core Backend Smoke:** `mvn test -Dtest=FinSyncApplicationTests,AccountApiTests,AdminApiTests,ProductionHardeningApiTests,AiAdvisoryApiTests`.
4. **AI Service Smoke:** `pytest src/ai-service/tests/test_analysis_api.py`.
5. **Admin Web Smoke:** `npm --prefix src/admin-web run build` + `npm --prefix src/admin-web run test:e2e`.
6. **Android Smoke:** `./gradlew -p src/mobile :app:testDebugUnitTest` + `:app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.finsync.ui.FinSyncAppTest,com.finsync.ui.AuthFlowTest,com.finsync.ui.Pa5ServerSmokeTest`.

### 7.6 Additional Work Products

#### 7.6.1 Detailed Test Results
Raw Surefire XML/TXT logs (`src/backend/target/surefire-reports/`), `pytest` verbose outputs, Playwright test reports, Gradle HTML/XML test reports, JMeter `.jtl`/HTML dashboards, PostgreSQL `EXPLAIN ANALYZE` outputs, and evidence packaged under `PA/PA5/evidence/execution/` and `PA/PA5/screenshots/testcases/UC1-*` through `UC6-*` (excluding build outputs and `node_modules`/`.venv` per `PA/PA5/README.md`).

#### 7.6.2 Additional Automated Functional Test Scripts
Tracked directly on **`main`** across `src/backend/src/test/`, `src/ai-service/tests/`, `src/admin-web/tests/`, `src/mobile/app/src/test/`, `src/mobile/app/src/androidTest/`, and exported Postman collections.

#### 7.6.3 Test Guidelines
Testing standards aligned with `PA/PA1/report.md` (Section D.4), `PA/PA2/report.md` (`NFR-M2`, `NFR-M5`, `NFR-M6`), `PA/PA3/use-cases/data-logic-use-cases.md` (Shared Flows `C1..C5`), and `PA/PA5/README.md`: deterministic financial assertions (no floating-point `double` for money), isolated test data, zero real secrets in fixtures or frontend builds, mandatory review/refinement of Spec Kit cases (`PA/PA5/spec-kit/`), and peer review before merge.

#### 7.6.4 Traceability Matrices

The master traceability matrix below maps FinSync Functional Groups, Use Cases, PA5 Demo Workflows, Business Rules, and NFRs to concrete automated and manual test assets on **`main`**:

| Functional Group | Use-Case IDs | Key Rules & NFRs | Automated Test Suites (`main`) | Manual / Non-Functional Verification |
|---|---|---|---|---|
| **Auth, Security & Profile** | `UC-ACC-01`, `UC-ACC-02` | `BR-SEC-02`, `NFR-S1..S3`, `NFR-S8..S9` | `AccountApiTests`, `AccountMilestone1ApiTests`, `AccountPersistenceTests`, `AccountValidationTests`, `AuthTest`, `AuthSessionTest`, `AccountContractTest`, `LocalProfileTest`, `AuthFlowTest`, `AuthBackendIntegrationTest`, `ProfileUiTest` | Password reset 15m expiry, Keystore logout wipe, HTTPS TLS check |
| **Wallets & Transfers** | `UC-CLI-01`, `UC-CLI-02`, `UC-CLI-03` | `BR-FIN-01`, `NFR-R3`, `NFR-P1..P2` | `PersonalFinanceApiTests`, `PersonalBalanceMathTests`, `ProductionHardeningApiTests`, `WalletTransferTest`, `DashboardTest`, `WalletFlowTest`, `TransferFlowTest`, `SoftLiquidOverviewTest` | Timed warm-load (`NFR-P2`), concurrent transfer stress, UC1 manual TCs |
| **Personal Transactions & Offline Sync** | `UC-CLI-04..07`, `UC-DL-02`, `UC-DL-12` | `BR-FIN-01`, `C1..C5`, `NFR-R5..R6`, `NFR-U1..U2` | `PersonalFinanceApiTests`, `TransactionTest`, `TransactionHistoryFilterTest`, `TransactionFlowTest`, `TransactionHistoryTest`, `TransactionValidationTest`, `UnifiedPa5LedgerTest` | 24h offline 100-change restart (`NFR-R5`), 3x replay & conflict (`NFR-R6`), 5-user usability (`NFR-U1..U2`) |
| **Budgets, Goals, Reports & Alerts** | `UC-CLI-08..09`, `UC-DL-13..14` | `NFR-U6`, `NFR-P1`, `NFR-P3` | `BudgetAndSavingsApiTests`, `BudgetAndSavingsMathTests`, `ReportApiTests`, `ReportAnalyticsAndExportTests`, `NotificationApiTests`, `NotificationRulesTests`, `ReportsTest`, `AnalyticsTest`, `MonthComparisonTest`, `ReportsFlowTest`, `ReportAnalyticsTest`, `AnalyticsFlowTest`, `Pa5ServerSmokeTest` | PDF/CSV visual export check, 80%/100% alert & progress % verification, UC2/UC4 manual TCs |
| **Groups, Splits, Funds & Settlements** | `UC-CLI-10..12`, `UC-DL-05..08` | `BR-FIN-02`, `NFR-P5`, `NFR-R3`, `NFR-R7`, `NFR-S4` | `GroupExpenseApiTests`, `ExpenseSplitCalculatorTests`, `DebtSettlementApiTests`, `DebtSimplificationEngineTests`, `GroupFinanceTest`, `GroupLedgerPersistenceTest`, `GroupRecordEditsTest`, `ServerSplitTest`, `PeopleTest`, `GroupFlowTest`, `GroupCompletionTest`, `ServerGroupIntegrationTest`, `DeviceGroupLedgerTest` | 20-member / 500-expense benchmark (`NFR-P5`), Postman S4-11 E2E collection, recipient-only negative tests, UC3 manual TCs |
| **Admin Web Portal & Governance** | `UC-ADM-01..04` | `BR-FIN-03`, `BR-SEC-01..02`, `NFR-P7`, `NFR-R8`, `NFR-C2` | `AdminApiTests`, `AdminAuditSupportTests`, `AdminBootstrapTests`, `ExchangeRateMathTests`, `ProductionHardeningApiTests`, `LocalBackendPermissionTest`, Playwright **`admin-pa5.spec.ts`**, **`demo4-rehearsal.spec.ts`** | Chrome/Edge/Firefox cross-browser UI check (`NFR-C2`), 100k-row `EXPLAIN ANALYZE` (`NFR-P7`), <2s Redis lock revocation, UC6 manual TCs |
| **AI Financial Advisor** | `UC-AI-01..06` | `BR-AI-01..09`, `NFR-P4`, `NFR-S7`, `NFR-R4` | `AiAdvisoryApiTests`, `AiAdvisoryEngineTests`, `src/ai-service/tests/test_analysis_api.py`, `Pa5ServerSmokeTest` | Live Gemini smoke test, 30s timeout/outage `BASIC` fallback drill, daily 5-request quota check, UC5 manual TCs |
| **UI Quality, Platform & Deployment** | Cross-cutting | `NFR-U3..U5`, `NFR-C1..C4`, `NFR-R1..R2`, `NFR-M1..M6` | `FrontendConsistencyTest`, `FinalUiQualityTest`, `TypographyIconReviewTest`, `ChromeNavigationTest`, `FullAppChromeTest`, `FinSyncApplicationTests`, `npm --prefix src/admin-web run build` | API 26 vs API 37 compatibility, 150% font scaling, 2h rehearsal (`NFR-R1`), backup/restore (`NFR-R2`), clean Docker install |

---

## 8. Testing Workflow

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Phạm Định Tiểu Long (`24120087`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

FinSync's testing workflow integrates RUP verification stages with Group 04's Scrum + Spec Kit lifecycle (**Specify → Plan → Tasks → Implement → Verify → Review**). Every Jira task requires peer review by a different team member before moving to **Done**.

```mermaid
flowchart LR
    A["1. Baseline Specs & Contracts<br/>(PA3 UCs, NFRs, Spec Kit Review)"] --> B["2. Test Design & Data Prep<br/>(>=50 PA5 Cases, Fixtures, seed-demo.ps1)"]
    B --> C["3. Unit & Contract Tests<br/>(JUnit, pytest, Android JVM, Vite tsc)"]
    C --> D["4. Build Packaging & Smoke<br/>(Docker Compose, Admin Web, Health Probes)"]
    D -->|Smoke Fail| E["Defect Logged in Jira<br/>& PA5 Bug Report"]
    E --> C
    D -->|Smoke Pass| F["5. System, UI & E2E Tests<br/>(Compose UI, Playwright E2E, Manual PA5 TCs)"]
    F --> G["6. NFR & Hardening Tests<br/>(JMeter Load, Security, Backup/Restore, Browsers)"]
    G --> H{"Exit Criteria Met?<br/>(0 P0/P1, >=70% Cov, 50+ TCs)"}
    H -->|No| E
    H -->|Yes| I["7. Test Evaluation Summary<br/>& PA5 Release Signoff"]
```

**Operational Execution Steps per Test Cycle:**

1. **Pre-Commit Developer Verification:** Authors run affected unit/contract/build checks (`mvn test`, `pytest`, `npm run build`, `./gradlew :app:testDebugUnitTest`) before opening a Pull Request.
2. **Peer Review Gate:** A designated reviewer validates code style (`NFR-M2`), test assertions, secret hygiene (`NFR-S5`), and Conventional Commits (`NFR-M5`) before merging into `main`.
3. **Build Acceptance & Smoke Gate:** QA/DevOps Lead builds the full Docker stack (`docker compose up --build -d --wait`), runs `scripts/seed-demo.ps1` / `src/admin-web/seed-pa5-demo.ps1`, and executes the Smoke Test Suite (including Playwright E2E).
4. **Automated & Manual Cycle Execution:** Run all 24 backend suites, Python AI tests, Admin Web Playwright specs, Android Compose instrumentation suites on API 26 and API 37 emulators, Postman E2E collections, and >=50 reviewed manual PA5 test cases.
5. **Non-Functional & Rehearsal Verification:** Execute JMeter load/stress runs, `EXPLAIN ANALYZE` volume checks, security negative suite, AI outage fallback drill, Chrome/Edge/Firefox cross-browser checks, PostgreSQL backup/restore drill, and 2-hour rehearsal before PA5 defense.
6. **Triage & Regression Closure:** Log all failures in Jira & PA5 Bug Report, keep resolved bugs documented, verify fixes with new regression tests, and publish the Test Evaluation Summary (`PA/PA5/`).

---

## 9. Environmental Needs

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Nguyễn Lê Đức Nhật (`24120403`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 9.1 Base System Hardware

| Resource | Quantity | Name and Type |
|---|---|---|
| **Application, Database & AI Test Server (Docker Host)** | 1 | Linux / macOS / Windows WSL2 host with >=2 vCPUs (4+ cores recommended), >=4 GiB RAM dedicated to Docker (8–16 GiB host RAM), >=20 GiB SSD storage. Runs `postgres`, `redis`, `backend`, `ai-service` (`127.0.0.1:8080`, `127.0.0.1:8001`), and Admin Web dev/preview server (`127.0.0.1:5173`). |
| **Android Test Devices / Emulators** | 2+ | 1x Android 8.0 (API 26) AVD (minimum compatibility per `NFR-C1`); 1x Android 10+ / API 37 AVD (`Medium_Phone_API_37.0`) or physical Android device with >=4 GiB RAM and >=10 Mbps / <=100 ms RTT network (`PA/PA2/report.md` Section 6). |
| **Test Repository & Artifact Server** | 1 | Private GitHub Repository (`FinSync`: `main` for integrated source, `documentation` for PA1–PA5 deliverables) + Jira Cloud project board. |
| **Test Development & Execution Workstations** | 5 | Group 04 member laptops (Windows 11 / macOS) equipped with JDK 21, Python 3.10+, Node 22.12+, Android Studio, Docker Desktop, and Postman/JMeter. |

### 9.2 Base Software Elements in the Test Environment

| Software Element Name | Version | Type and Other Notes |
|---|---|---|
| **OpenJDK (Temurin / Oracle JDK)** | 21 | Backend runtime & compiler (`pom.xml` `<java.version>21</java.version>`); JDK 17/21 for Android Gradle builds. |
| **Spring Boot** | 4.1.1 | Backend framework (`fin-sync-api`, WebMVC, Security, OAuth2 JOSE, JPA, Flyway, Actuator, Mail). |
| **PostgreSQL** | 16 (`postgres:16-alpine`) | Primary relational DBMS (`FinSync` DB, 22 tables via Flyway `V1..V10`). |
| **Redis** | 7 (`redis:7-alpine`) | Session/JWT blacklist store (`--appendonly yes --maxmemory-policy noeviction`). |
| **Python & FastAPI** | Python >=3.10, FastAPI >=0.111.0, Uvicorn >=0.30.0, Pydantic >=2.7.0 | AI Financial Advisor internal microservice (`src/ai-service`). |
| **Node.js, React, TypeScript & Vite** | Node 22.12+, React 19.2.0, TS ~5.9.3, Vite ^7.3.0 | Web Administration Portal runtime & build toolchain (`src/admin-web`). |
| **Android SDK / Gradle / Kotlin / Compose** | AGP 9.4.1, Gradle 9.6.0, Kotlin 2.2.10, Compose BOM 2026.02.01, `minSdk 26`, `compileSdk 37` | Android client build and instrumentation test platform (`src/mobile`). |
| **Docker Engine & Docker Compose** | Docker 24+ / Compose v2 | Container orchestration (`docker-compose.yml` with `alpine:3.21` `init-secrets`). |
| **PowerShell / Bash** | PowerShell 7 (`pwsh`) / zsh / bash | Executing `scripts/seed-demo.ps1`, `src/admin-web/seed-pa5-demo.ps1`, smoke scripts, and backup/restore drills. |
| **Desktop Web Browsers (`NFR-C2`)** | Latest 2 stable Chrome, Edge, Firefox | Executing Admin Web manual/Playwright verification (`127.0.0.1:5173` / HTTPS reverse proxy) and Swagger UI (`/swagger-ui.html`). |

### 9.3 Productivity and Support Tools

| Tool Category or Type | Tool Brand Name | Vendor or In-house | Version |
|---|---|---|---|
| **Test & Project Management / Defect Tracking** | Atlassian Jira | Commercial (Cloud Free) | Cloud |
| **Source Control & Code Review** | GitHub (Git) | Commercial | Cloud |
| **Backend Automated Functional & Unit Testing** | JUnit 5, Spring Boot Test (`MockMvc`), Maven Surefire | Open Source | Spring Boot 4.1.1 / Maven 3.9+ |
| **AI Service Automated Testing** | `pytest`, `httpx`, `PyYAML` | Open Source | `pytest >=8.0.0`, `httpx >=0.27.0` |
| **Admin Web Automated E2E Testing** | Playwright (`@playwright/test`) | Open Source (Microsoft) | `^1.58.0` |
| **Mobile Automated Unit & UI Testing** | JUnit 4, AndroidX Test (`AndroidJUnit4`), Compose `ui-test-junit4` | Open Source | JUnit 4.13.2, Compose BOM 2026.02.01 |
| **API Exploratory & E2E Testing** | Postman & Swagger UI (`springdoc-openapi`) | Commercial / Open Source | Postman latest / Springdoc 3.0.2 |
| **Performance & Load Testing** | Apache JMeter | Open Source | 5.6+ |
| **Test Coverage Monitor & Profiler** | JaCoCo, Spring Boot Actuator, Android Studio Profiler, `docker stats` | Open Source | Latest compatible |
| **DBMS & Data-Generation Tools** | PostgreSQL `psql`, `pg_dump` / `pg_restore`, `scripts/seed-demo.ps1`, `seed-pa5-demo.ps1` | Open Source / In-house | PostgreSQL 16 / PA5 scripts |

### 9.4 Test Environment Configurations

| Configuration Name | Description | Implemented in Physical Configuration |
|---|---|---|
| **Standard User Online Configuration** | Android 10+ / API 37 emulator (4 GiB RAM, >=10 Mbps, <=100 ms RTT) connected via `http://10.0.2.2:8080` to local Docker Compose stack (`backend`, `ai-service`, `postgres`, `redis`) with live or mocked LLM key. | Local Workstation + Android Studio AVD (`Medium_Phone_API_37.0`) + Docker Desktop. |
| **Minimum Supported Mobile Configuration (`NFR-C1`)** | Android 8.0 (API 26) emulator validating backward compatibility of Keystore encryption, HTTP client (`AccountHttp`), and Compose layouts. | Local Workstation + Android API 26 AVD. |
| **Admin Web Browser & Proxy Configuration (`NFR-C2`)** | Desktop Chrome, Microsoft Edge, and Firefox accessing `src/admin-web` at `http://127.0.0.1:5173` with `FINSYNC_API_PROXY` routed to Spring Boot (`http://127.0.0.1:8080` or QA backend port) and bootstrap admin credentials configured via environment variables. | Local Workstation + Node 22.12+ + Playwright browsers. |
| **Accessibility & Large Text Configuration (`NFR-U3`)** | Android emulator with system font scale set to **150%**, verifying >=48 dp touch targets and non-clipped controls. | Android AVD Accessibility Settings + Compose UI Test (`FinalUiQualityTest`). |
| **Bilingual & Multi-Currency Configuration (`NFR-U4`)** | User profiles configured with Vietnamese/English labels and mixed `VND` (scale 0) + `USD` (scale 2) wallets, groups, and exchange rates (`V10`). | Seeded accounts via `scripts/seed-demo.ps1` + unit/UI test fixtures. |
| **Offline & Poor-Network Configuration (`NFR-R5`, `NFR-R6`)** | Android emulator toggled to Airplane Mode / high-latency profile for 24-hour queued transaction persistence, restart durability, and sync conflict testing. | Android Emulator Extended Controls (Cellular/Network Off). |
| **AI Degraded / Fallback Configuration (`NFR-R4`, `BR-AI-05`)** | Docker stack running with empty `GEMINI_API_KEY`/`FINSYNC_AI_API_KEY`, stopped `ai-service`, or 30s timeout fault injection to confirm seamless `BASIC` fallback. | Docker Compose `.env` override / mock HTTP provider. |
| **Server Load & Volume Configuration (`NFR-P3`, `NFR-P7`)** | Dedicated Linux/Docker host (>=2 vCPU, 4 GiB RAM) seeded with 100 users x 100 txns (and 100k user rows for `NFR-P7`), driven by headless JMeter client without mobile emulators running. | Dedicated Docker Host + JMeter CLI. |

---

## 10. Responsibilities, Staffing, and Training Needs

> *Performed by: Phạm Định Tiểu Long (`24120087`) & Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Ngô Thái Hòa (`24120051`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 10.1 People and Roles

Group 04 operates as a 5-member cross-functional full-stack engineering team (`PA/PA2/report.md`, `PA/PA3/report.md`, `PA/PA5/PA5_Task_Assignment.md`). Each RUP testing role is explicitly assigned to team members below:

| Role | Minimum Resources Allocated | Team Member(s) | Specific Responsibilities |
|---|---|---|---|
| **Test Manager** | 0.5 FTE (shared) | **Phạm Định Tiểu Long** (`24120087` — PM / Leader / BA)<br>**Vương Đắc Gia Khiêm** (`24120342` — QA / DevOps Lead) | - Own Test Plan schedule, scope gates, and risk tracking in Jira.<br>- Coordinate Test Cycles across Builds 0–3 and Final Build.<br>- Facilitate bug triage, review Test Evaluation Summaries, and sign off release readiness. |
| **Test Analyst** | 1.0 FTE (shared) | **Vương Đắc Gia Khiêm** (Lead)<br>**Phạm Định Tiểu Long** (BA)<br>**Ngô Thái Hòa** (AI Specs) | - Review and refine generated PA3–PA4 Spec Kit test cases into >=50 PA5 functional cases across >=5 use cases (`PA5-16`).<br>- Evaluate perceived product quality, usability trial timings (`NFR-U1..U2`), Bug Report completeness (`PA5-17`), and Jira defect/change requests. |
| **Test Designer** | 1.0 FTE (shared) | **Vương Đắc Gia Khiêm** (E2E/JMeter/CI)<br>**Nguyễn Lê Đức Nhật** (Backend/DB)<br>**Nguyễn Phú Đạt** (Android UI + Admin Web Playwright)<br>**Ngô Thái Hòa** (AI Service) | - Maintain automated test architecture across JUnit 5, `pytest`, Playwright (`admin-pa5.spec.ts`, `demo4-rehearsal.spec.ts`), Compose UI Test (`Pa5ServerSmokeTest`, `UnifiedPa5LedgerTest`), Postman, and JMeter.<br>- Establish testability hooks (deterministic clock/rounding fixtures, OpenAPI assertions, Compose `testTag`s, AI mock providers). |
| **Tester** | 2.0 FTE (shared across all 5 members) | All 5 members (peer-review rule: author != reviewer) | - Implement and execute unit, integration, instrumentation, Playwright E2E, and >=50 manual test cases with screenshot evidence.<br>- Log defects with reproducible evidence in Jira & PA5 Bug Report; execute regression retests after fixes. |
| **Test System Administrator** | 0.5 FTE | **Vương Đắc Gia Khiêm** (DevOps Lead) | - Provision and maintain `docker-compose.yml`, secret generation (`init-secrets`), Admin Web proxy setup, JMeter runner, and rehearsal probe scripts (`PA5-18`).<br>- Execute clean installation verification and 2-hour pre-demo rehearsal (`NFR-R1`). |
| **Database Administrator / Manager** | 0.5 FTE | **Nguyễn Lê Đức Nhật** (Backend Lead)<br>**Vương Đắc Gia Khiêm** (Backup/Restore) | - Maintain Flyway migrations (`V1..V10`), 100k-user volume seeding, and `EXPLAIN ANALYZE` index tuning (`NFR-P7`).<br>- Execute and document PostgreSQL backup and <=30-minute restore drill (`NFR-R2`). |
| **Designer & Implementer (Testability Support)** | 2.5 FTE (shared) | **Nguyễn Lê Đức Nhật** (Backend)<br>**Nguyễn Phú Đạt** (Android & Admin Web)<br>**Ngô Thái Hòa** (AI Service) | - Maintain production and test-support utilities (`BankFixtureActivity`, `TestKeyboard`, `scripts/seed-demo.ps1`, `src/admin-web/seed-pa5-demo.ps1`, backend test harnesses).<br>- Resolve defects (`PA5-12`, `PA5-15`, AI fixes) and add regression unit tests for every fixed bug. |

### 10.2 Staffing and Training Needs

- **Staffing Model:** All five Group 04 members contribute ~10–11 hours/week (~110 team hours per two-week sprint, per `PA/PA2` & `PA/PA3`). Because QA is embedded rather than siloed, every PR targeting `main` must include passing automated tests and be peer-reviewed by another member before merge.
- **Just-In-Time (JIT) Training & Readiness:**
  - *Completed in Sprints 2–4:* Spec Kit contract workflow (all 5 members), Kotlin / Jetpack Compose UI testing (Nguyễn Phú Đạt), Spring Boot / Flyway / PostgreSQL / Redis security testing (Nguyễn Lê Đức Nhật), FastAPI `pytest` & Gemini/OpenAI schema validation (Ngô Thái Hòa), and Postman E2E evidence capture (Vương Đắc Gia Khiêm).
  - *Sprint 5 / PA5 Execution Focus:* Playwright E2E testing for Admin Web (`admin-pa5.spec.ts`, `demo4-rehearsal.spec.ts`), JMeter non-GUI load scripting (`NFR-P3`), PostgreSQL `pg_dump`/`pg_restore` drill automation (`NFR-R2`), Android API 26 compatibility profiling (`NFR-C1`), and Spec Kit test case refinement/manual evidence collection (`PA5-16`, `PA5-17`).

---

## 11. Iteration Milestones

> *Performed by: Phạm Định Tiểu Long (`24120087`) & Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Ngô Thái Hòa (`24120051`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

Milestones align the RUP testing lifecycle with FinSync's 5-Sprint / PA1–PA5 course schedule and incremental Build Plan (`PA/PA2/report.md`, `PA/PA3/report.md`, `PA/PA4/report.md`, `PA/PA5/`):

| Milestone | Planned Start Date | Actual Start Date | Planned End Date | Actual End Date | Notes / Verification Focus |
|---|---|---|---|---|---|
| **Iteration / Master Plan Agreed (PA1–PA2)** | 2026-10-10 | 2026-10-10 | 2026-10-25 | 2026-10-22 | PA2 Project Plan, Vision, NFRs, and Build 0 skeleton smoke tests verified. |
| **Requirements & Use Cases Baselined (PA3)** | 2026-10-26 | 2026-10-26 | 2026-11-04 | 2026-11-04 | 32 use cases (`UC-CLI`, `UC-ACC`, `UC-ADM`, `UC-AI`, `UC-DL`) & prototypes baselined. |
| **Architecture & UI Baselined (PA3–PA4)** | 2026-11-01 | 2026-11-01 | 2026-11-22 | 2026-12-06 | PA4 RUP SAD, C4 diagrams, Flyway `V1..V10`, and Soft Liquid Compose UI baselined. |
| **Build 1 Delivered & Tested (Core Finance)** | 2026-11-02 | 2026-11-02 | 2026-11-08 | 2026-11-06 | Auth, Profile, Wallets, Personal Transactions end-to-end verified (PA3). |
| **Build 2 Delivered & Tested (Groups & Debts)** | 2026-11-09 | 2026-11-17 | 2026-11-22 | 2026-12-06 | Groups, Shared Fund, Splits, Debt Simplification, Postman S4-11 E2E verified (PA4). |
| **Build 3 (RC) Merged & Delivered to Test (`main`)** | 2026-12-07 | 2026-12-07 | 2026-12-24 | 2026-12-24 | Backend (`df03cc6`), AI Service (`7cd3724`), React Admin Web + PA5 Android (`97c17e7`), and budget/goal progress (`10a26af`) merged into `main`. |
| **Build 3 Test Cycle Execution & Hardening** | 2026-12-16 | 2026-12-16 | 2026-12-26 | *In Progress* | Full automated regression (24 BE + 1 AI + 2 Playwright + 56 Mobile test suites), >=50 manual PA5 TCs, JMeter load, security & fallback drills. |
| **Final Build Delivered & Accepted into Test** | 2026-12-26 | *TBD* | 2026-12-27 | *TBD* | Defect fixes merged to `main`, clean Docker install + `seed-demo.ps1` + backup/restore drill (`NFR-R2`). |
| **2-Hour Pre-Demo Rehearsal & Usability Trials** | 2026-12-27 | *TBD* | 2026-12-28 | *TBD* | `NFR-R1` (>=95% 1-min health probes), `PA5-Demo` 15-min rehearsal (2x), and `NFR-U1..U2` (5 participants). |
| **Iteration Assessment Review & PA5 Signoff** | 2026-12-28 | *TBD* | 2026-12-29 | *TBD* | Test Report & Bug Report finalized on `documentation`; `PA5-Group04.zip` package and live defense ready. |

---

## 12. Risks, Dependencies, Assumptions, and Constraints

> *Performed by: Phạm Định Tiểu Long (`24120087`) & Vương Đắc Gia Khiêm (`24120342`) | Reviewed by: Ngô Thái Hòa (`24120051`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 12.1 Risks

| Risk (ID) | Likelihood / Impact | Mitigation Strategy | Contingency (If Risk Is Realized) |
|---|---|---|---|
| **R-TP-01 (R4): External LLM quota exhaustion, high latency (>30s), or malformed JSON** | Medium / High | Enforce 30s timeout + single retry, strict Pydantic/JSON schema validation, daily 5-request cap (`BR-AI-06`), and deterministic mocked tests in CI. | Automatically degrade to backend `BASIC` rule-based analysis (`BR-AI-09`) with UI warning banner; use mocked provider for regression suites while reserving live Gemini key for smoke/demo. |
| **R-TP-02 (R7/R9): Monetary precision or rounding discrepancies (VND vs. USD, concurrent writes)** | Medium / High | Enforce `BigDecimal` + `MoneyValidation.allowedScale(currency)` everywhere (including AI baselines), run `ExpenseSplitCalculatorTests`, `DebtSimplificationEngineTests`, `ExchangeRateMathTests`, and concurrent lock tests on every build. | Block release (`P0` defect), halt test cycle, patch rounding/locking logic, and re-run full financial invariant suite. |
| **R-TP-03 (R5): Cross-tier contract drift across Android ↔ Admin Web ↔ Backend ↔ AI Service** | Medium / High | Validate OpenAPI specs (`ProductionHardeningApiTests`, `test_analysis_api.py`), run `admin-pa5.spec.ts` + `Pa5ServerSmokeTest` after merges into `main`. | Freeze schema changes immediately, reconcile failing DTOs against `specs/003-personal-finance-admin-ai/contracts/` & `PA5-FRONTEND-HANDOFF.md`, and re-run affected E2E suites. |
| **R-TP-04 (R8): Flaky Android emulator UI tests, Playwright browser timing, or offline sync race conditions** | Medium / Medium | Standardize AVD specs (API 26 & API 37), disable emulator animations, use `TestKeyboard.kt` and `waitForIdle()`, configure single-worker Playwright (`workers: 1`), and test 3x idempotent replay explicitly. | Re-run failed UI suite in isolation with logcat/video/Playwright trace capture to separate test-harness flakiness from genuine app bugs; fix root cause before signoff. |
| **R-TP-05: Inadequate or polluted test data between cycles** | Medium / Medium | Use disposable Docker volumes (`docker compose down -v`), automated `scripts/seed-demo.ps1` & `src/admin-web/seed-pa5-demo.ps1`, and clean DB resets per test run. | Wipe test database volume, re-apply Flyway `V1..V10`, re-run demo seeders, and restart impacted test cycle. |
| **R-TP-06 (R6): Secret exposure or incomplete RBAC enforcement across Mobile / Admin Web** | Low / High | Mount `DB_PASSWORD`, `JWT_SECRET`, `AI_SERVICE_TOKEN` solely via `init-secrets` (`/run/finsync/`, `chmod 400`); verify `src/admin-web` `dist/` excludes `.env`/bootstrap admin credentials; run `AdminApiTests`, `admin-pa5.spec.ts`, and `ProductionHardeningApiTests` (<2s Redis lock revocation). | Immediately rotate exposed credentials, scrub git history if committed, and classify RBAC bypass as `P0` release blocker. |

### 12.2 Dependencies

| Dependency Between | Potential Impact of Dependency | Owners |
|---|---|---|
| Backend Flyway Migrations (`V1..V10`) → All Integration, Volume, Playwright & Seeder Tests | Schema or constraint errors block backend boot, `seed-demo.ps1`, and all downstream API/UI tests. | Nguyễn Lê Đức Nhật, Vương Đắc Gia Khiêm |
| Docker `init-secrets` → `postgres`, `backend`, `ai-service` | Failure to mount `/run/finsync/AI_SERVICE_TOKEN` or `DB_PASSWORD` causes `401`/`503` service-to-service failures. | Vương Đắc Gia Khiêm, Ngô Thái Hòa |
| Backend Admin/AI Contracts (`/api/v1/admin/**`, `/api/v1/ai/analyses`) → Admin Web (`api.ts`) & Android (`AiAdvisorScreen.kt`) | DTO mismatch or proxy misconfiguration (`FINSYNC_API_PROXY` / `AccountHttp` 35s read timeout) causes E2E failures or false timeouts. | Nguyễn Phú Đạt, Ngô Thái Hòa, Nguyễn Lê Đức Nhật |
| Stable Docker Host, Node 22.12+ & Android Emulators → NFR Load/Browser/Compatibility Verification | Under-provisioned host hardware or missing browser drivers (`msedge`/`chromium`/`firefox`) invalidates `NFR-P*`/`NFR-C2` runs. | Vương Đắc Gia Khiêm |

### 12.3 Assumptions

| Assumption to Be Proven | Impact of Assumption Being Incorrect | Owners |
|---|---|---|
| Local Docker Compose host (>=2 vCPU, 4 GiB RAM) is representative of the PA5 demo environment. | Latency metrics (`NFR-P1`, `NFR-P3`) may deviate if final live demo runs on constrained or remote hardware. | Vương Đắc Gia Khiêm, Phạm Định Tiểu Long |
| External LLM APIs (Google Gemini / OpenAI) remain reachable during live demo, with `BASIC` fallback acceptable during outages. | Live personalized AI narratives would fall back to deterministic `BASIC` recommendations during defense. | Ngô Thái Hòa |
| Five first-time volunteer participants are available for `NFR-U1` and `NFR-U2` usability trials before final signoff. | Usability NFR acceptance evidence would be incomplete or delayed. | Phạm Định Tiểu Long, Nguyễn Phú Đạt |
| Test accounts and synthetic datasets (`seed-demo.ps1`, `seed-pa5-demo.ps1`) contain zero real personal financial data. | Using real personal data would violate privacy rules and academic ethics. | All Team Members |

### 12.4 Constraints

| Constraint On | Impact Constraint Has on Test Effort | Owners |
|---|---|---|
| **Non-Custodial Architectural Mandate (`BR-FIN-01`)** | All payment and settlement tests must simulate external confirmation; no real bank sandbox or payment gateway hooks exist. | Phạm Định Tiểu Long, Nguyễn Lê Đức Nhật |
| **Academic Course Schedule & 5-Member Capacity (~110h/sprint)** | Testing relies heavily on automated regression suites (JUnit, `pytest`, Playwright, Compose UI Test) complemented by >=50 focused manual functional test cases (`PA/PA5/PA5-2026.md`). | Phạm Định Tiểu Long, Vương Đắc Gia Khiêm |
| **External AI API Cost & Daily Quota (`AI_DAILY_LIMIT=5`)** | High-volume performance/load tests must exclude live external LLM calls and test AI failure/throughput against local mocks. | Ngô Thái Hòa, Vương Đắc Gia Khiêm |
| **Single-Platform Mobile Target (Android API 26+) & Web Admin Only** | Mobile compatibility matrix is bounded to Android emulators/devices (iOS excluded); desktop browser matrix applies to `src/admin-web` (`NFR-C2`). | Nguyễn Phú Đạt |

---

## 13. Management Process and Procedures

> *Performed by: Vương Đắc Gia Khiêm (`24120342`) & Phạm Định Tiểu Long (`24120087`) | Reviewed by: Ngô Thái Hòa (`24120051`) | Edited by: Vương Đắc Gia Khiêm (`24120342`)*

### 13.1 Measuring and Assessing the Extent of Testing

Testing progress and completeness are measured quantitatively at the end of every test cycle using five metrics tracked by the QA Lead:

1. **Test Case Execution Rate:** `(Executed Test Cases / Total Planned Test Cases) × 100%` (Target: 100% by Exit Gate, including >=50 manual PA5 functional cases).
2. **Test Pass Rate:** `(Passed Test Cases / Executed Test Cases) × 100%` (Target: 100% automated, >=95% overall).
3. **Requirements & Use-Case Coverage:** Count of the 32 Use Cases (`UC-*`) and 37 NFRs (`NFR-*`) backed by at least one executed passing test artifact (Target: 100% of in-scope items).
4. **Code Coverage (`NFR-M1`):** JaCoCo line coverage on backend financial engines (Target: >=70%).
5. **Defect Burn-Down & Escape Rate:** Open defects grouped by severity (`P0`–`P3`) and subsystem; trend must reach `0 P0` and `0 P1` before Final Release approval while retaining historical fixed-defect records in the PA5 Bug Report.

### 13.2 Assessing the Deliverables of this Test Plan

Every test deliverable listed in Section 7 undergoes a mandatory peer-review check (per PA1/PA2 Team Contract: **Author != Reviewer**) against the following quality criteria:

- **Completeness:** All required sections, commit SHAs on `main`, environment configurations, and raw logs/screenshots (`PA/PA5/`) are present and linked, with attribution lines under section headings.
- **Reproducibility:** Any other team member or TA can reproduce the reported test result using the documented commands (`mvn test`, `pytest`, `npm run build` / `npm run test:e2e`, `./gradlew`, `docker compose`, `scripts/seed-demo.ps1`).
- **Traceability:** Every reported test result and defect maps explicitly to a Use Case ID (`UC-*`), Business Rule (`BR-*`), or NFR ID (`NFR-*`), and refined Spec Kit cases document their review rationale.
- **Accuracy:** Pass/fail counts match raw tool outputs verbatim (Surefire XML, `pytest` summary, Playwright report, Gradle Android test report, JMeter `.jtl`).

### 13.3 Problem Reporting, Escalation, and Issue Resolution

Defects and test-process blockers follow a standardized Jira & PA5 Bug Report lifecycle:

| Severity | Definition | Target Resolution SLA | Escalation Path |
|---|---|---|---|
| **P0 — Blocker** | System fails to start, migration/schema breaks, financial corruption/negative overdraw, RBAC bypass, Admin Web security leak, or PII leaked to LLM. | Immediate (<12 hours); halts affected test cycle. | Escalate immediately via Discord/Zalo to PM (Long), QA Lead (Khiêm), and Subsystem Lead. |
| **P1 — Critical** | Core use-case Basic Flow fails, AI fallback breaks, offline queue loses data, or `NFR-P3`/`NFR-S*` fails. | Within 24–48 hours (must close before Exit Gate). | Assigned in Jira to Subsystem Lead; reviewed daily until verified closed. |
| **P2 — Major** | Alternative/Exception flow defect, non-blocking UI layout glitch on Mobile or Admin Web, or minor performance deviation with workaround. | Within current sprint / before Final Build. | Triaged during Weekly Scrum; scheduled in Jira backlog. |
| **P3 — Minor** | Cosmetic text/spacing issue, minor log warning, or non-critical enhancement request. | Deferred or fixed if buffer permits. | Documented in Test Evaluation Summary as known minor issue. |

**Resolution Workflow:** `Open (To Do)` → `Assigned & Investigating (In Progress)` → `Fix Committed to main + Regression Test Added` → `Peer Reviewed & QA Retested (Screenshot Captured)` → `Closed (Done)` (or `Reopened` if verification fails). All fixed defects remain listed in `PA/PA5/report.md` Section A.5 with retest status.

### 13.4 Managing Test Cycles

Each test cycle (Build 1, Build 2, Build 3 RC on `main`, Final Build) is controlled through four checkpoints:

1. **Cycle Kickoff:** PM and QA Lead freeze the candidate commit SHA on `main`, confirm Entry Criteria (Section 6.2.1), and publish the cycle's targeted test scope in Jira.
2. **Execution & Daily Sync:** Testers execute assigned automated/manual suites and report blockers asynchronously on Discord/Zalo and during Weekly Scrum meetings.
3. **Defect Triage:** QA Lead and Subsystem Leads classify newly discovered issues (`P0`–`P3`), decide whether fixes enter the current cycle or trigger a fresh candidate build, and update the regression list.
4. **Cycle Closure:** QA Lead verifies Exit Criteria (Section 6.2.2), archives raw reports/screenshots on `documentation` under `PA/PA5/`, and issues the Cycle Evaluation Summary.

### 13.5 Traceability Strategies

FinSync enforces bidirectional traceability across four dimensions:

- **Coverage of Testing against Specifications:** Every functional requirement (`FR-*`), use case (`UC-*`), business rule (`BR-*`), and NFR (`NFR-*`) in `PA/PA2`, `PA/PA3`, and `docs/` is mapped to specific automated suites and manual procedures (Section 7.6.4) to expose untested gaps immediately.
- **Motivations for Testing:** Each test suite is linked back to its motivating risk (`R1..R9`) or quality attribute so low-value or redundant tests can be retired while high-risk areas (monetary math, RBAC, AI privacy) remain protected.
- **Software Design Elements:** Test suites map directly to architectural components on `main` (`Controller`/`Service`/`Repository` in `src/backend`, `app/main.py` & `schemas.py` in `src/ai-service`, `src/admin-web/src/**`, `ui/**` & `auth/**` in `src/mobile`), enabling targeted regression re-execution whenever a module changes.
- **Resulting Change Requests & Defects:** Every Jira defect, PA5 Bug Report row, and `Changes.md` entry references the exact failing test case ID and commit SHA (`Conventional Commits`), guaranteeing that every bug fix is accompanied by a verified regression test before closure.

### 13.6 Approval and Signoff

Approval of this Test Plan authorizes execution of the PA5 Master / Iteration testing cycles on `main`. Final signoff confirms that Exit Criteria (Section 6.1.2) have been satisfied and FinSync is approved for PA5 submission and live demonstration.

| Role | Incumbent (Group 04) | Plan Approval Signature / Date | Final Release Signoff / Date |
|---|---|---|---|
| **Project Manager / Group Leader / BA** | Phạm Định Tiểu Long (`24120087`) | *Pending Review* | *Pending PA5 Exit* |
| **QA Lead & DevOps** | Vương Đắc Gia Khiêm (`24120342`) | *Updated for `main` — 25/Dec/2026* | *Pending PA5 Exit* |
| **Backend Lead** | Nguyễn Lê Đức Nhật (`24120403`) | *Pending Review* | *Pending PA5 Exit* |
| **UI/UX Designer & Frontend Lead** | Nguyễn Phú Đạt (`24120038`) | *Pending Review* | *Pending PA5 Exit* |
| **AI Feature Lead & Documentation** | Ngô Thái Hòa (`24120051`) | *Updated for `main` — 25/Dec/2026* | *Pending PA5 Exit* |
