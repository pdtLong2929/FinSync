# Implementation Plan: Personal Finance, Budgeting, Savings, Reporting, System Administration & AI Financial Advisor (Build 3 / PA5)

> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Nguyen Le Duc Nhat (24120403)*

**Branch**: `003-personal-finance-admin-ai` (`main` commits `c161248`..`df03cc6`) | **Date**: `2026-12-06` | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/003-personal-finance-admin-ai/spec.md` and authoritative DB design `database_design.md` (Final v1.0, 22 tables + `V10` `exchange_rates`).

---

## Summary

Build 3 + PA5 Prep (Milestones M1–M8 & `V10`) completes the remaining backend functional groups, reference exchange rates (`UC-ADM-04 AF-03`), and cross-cutting production hardening on top of the PA3 (`V1`) and PA4 (`V2`–`V3`) foundation, delivering **23 / 23** relational tables (`V1`–`V10`), **17** REST controllers, deterministic calculation engines, zero-dependency PDF/Excel exports, live RBAC system administration, and an anonymized AI Financial Advisor bridge (`port 8001` FastAPI + deterministic `BASIC` fallback).

---

## Technical Context

**Languages & Runtimes**:
- **Backend API**: Java 21 LTS (`src/backend/`)
- **AI Microservice**: Python 3.11+ / FastAPI (`src/ai-service/`, port `8001`)
- **Mobile Client**: Kotlin / Android Jetpack Compose (`src/mobile/`)
- **Admin Web Portal**: React + TypeScript (`src/admin-web/`)

**Primary Backend Dependencies (`src/backend/pom.xml`)**:
- Spring Boot `4.1.1` (`spring-boot-starter-web`, `spring-boot-starter-security`, `spring-boot-starter-data-jpa`, `spring-boot-starter-data-redis`, `spring-boot-starter-validation`, `spring-boot-starter-actuator`)
- Hibernate ORM `7.4.5` (`spring.jpa.hibernate.ddl-auto=validate`, `open-in-view=false`)
- Jackson 3 (`tools.jackson.databind.*`, `fail-on-unknown-properties=true` — **no** `com.fasterxml.jackson.*`)
- Flyway (`flyway-core` + `flyway-database-postgresql`)
- SpringDoc OpenAPI `3.0.2` (`org.springdoc:springdoc-openapi-starter-webmvc-ui:3.0.2`)
- Lombok (`@Getter`, `@Setter`, `@NoArgsConstructor`, `@RequiredArgsConstructor`, `@Slf4j`)

**Storage & Infrastructure**:
- PostgreSQL `16-alpine` (Flyway `V1`–`V10`, `23 / 23` tables)
- Redis `7-alpine` (`--appendonly yes --maxmemory-policy noeviction`) for JWT `jti` denylist and atomic Lua AI daily rate limiting
- Docker Compose (`docker-compose.yml`) with `init-secrets`, `postgres`, `redis`, `backend` (`AI_SERVICE_*`, `CORS_ALLOWED_ORIGINS`, `FINSYNC_BOOTSTRAP_ADMIN_*`)

**Testing**:
- Pure Unit Tests (11 classes): `ExpenseSplitCalculatorTests`, `DebtSimplificationEngineTests`, `AccountValidationTests`, `PersonalBalanceMathTests`, `BudgetAndSavingsMathTests`, `NotificationRulesTests`, `ReportAnalyticsAndExportTests`, `AdminAuditSupportTests`, `AiAdvisoryEngineTests`, `AdminBootstrapTests`, `ExchangeRateMathTests`
- Live Integration Suites (13 `@SpringBootTest` classes): `FinSyncApplicationTests`, `AccountPersistenceTests`, `AccountApiTests`, `AccountMilestone1ApiTests`, `GroupExpenseApiTests`, `DebtSettlementApiTests`, `PersonalFinanceApiTests`, `BudgetAndSavingsApiTests`, `NotificationApiTests`, `ReportApiTests`, `AdminApiTests`, `AiAdvisoryApiTests`, `ProductionHardeningApiTests` (**64 / 64 PASS** on PostgreSQL 16 + Redis 7)

---

## Core Architecture & Engineering Decisions

```mermaid
flowchart LR
    Mobile["Android Client (Kotlin / Compose)"] -->|Bearer JWT| API["Spring Boot 4.1.1 API (:8080)"]
    AdminWeb["Admin Web (React + TS)"] -->|Bearer JWT + ADMIN_WEB| API
    API -->|Flyway V1-V10 / JPA validate| PG[("PostgreSQL 16 (23 Tables)")]
    API -->|JWT Denylist + Lua Rate Limit| Redis[("Redis 7")]
    API -->|POST /api/v1/advisory/analyze (PII-Free, 30s + 1 retry)| AI["FastAPI AI Service (:8001)"]
    AI -->|Structured JSON| Gemini["Google Gemini API"]
```

1. **Deterministic Lock Ordering (`database_design.md` §4.5)**:
   - Always acquire `PESSIMISTIC_WRITE` locks top-down: `groups -> users -> personal_wallets -> savings_goals -> child rows`.
   - Multi-wallet transfers and admin user lock/unlock lock entities in ascending `UUID` order to prevent cyclic deadlocks.
2. **Non-Blocking External AI Execution (`AiAdvisoryServiceImpl`)**:
   - **Phase 1** (`TransactionTemplate` `readOnly = true`): checks cached `(user_id, analysis_month)` or prepares `PreparedAdvisoryInput` with zero write locks held.
   - **External Call** (outside DB transaction): consumes daily Redis Lua token (`ai:rate:{userId}:{yyyy-MM-dd}`, TTL `86400s`, fail-closed `503` if Redis is down), calls `HttpAiAdvisoryClient` (`30s` timeout, `1` retry) with `CAT_*`/`GOAL_*` aliases, validates response schema/aliases/currency scale/income cap, or falls back to `AiAdvisoryEngine.buildBasicResult`.
   - **Phase 2** (`TransactionTemplate` read-write): locks `users` row, verifies `generation_number` / `version`, upserts `ai_analyses`, and emits `AI_READY` notification atomically.
3. **Hibernate 7 JSON `@Version` Stability**:
   - `AiAnalysis` maps `inputSnapshot`, `result`, and `applicationHistory` as `String` (`@JdbcTypeCode(SqlTypes.JSON)`), serialized/deserialized via Jackson 3 `ObjectMapper`, preventing spurious Hibernate 7 JSON dirty-check `@Version` bumps during read operations.
4. **Live RBAC Enforcement**:
   - `SessionValidator` returns `UserRole` directly from PostgreSQL on every authenticated request; `JwtAuthenticationFilter` populates `ROLE_USER` / `ROLE_ADMIN`; `SecurityConfig` restricts `/api/v1/admin/**` via `.hasRole("ADMIN")`.
5. **Zero-Dependency Report Exports (`ReportExportSupport`)**:
   - Generates multi-page PDF 1.4 documents (`%PDF-1.4` + `xref` table + ASCII/diacritic normalization) and multi-sheet OOXML `.xlsx` workbooks (`java.util.zip.ZipOutputStream`) using pure JDK 21 APIs.

---

## Backend Package Structure (`src/backend/src/main/java/com/finsync/`)

| Layer | Key Classes Implemented in M1–M8 |
|---|---|
| `config/` | `SecurityConfig`, `OpenApiConfig`, `AdminBootstrapRunner` |
| `security/` | `JwtTokens`, `JwtAuthenticationFilter`, `SessionValidator`, `SessionPrincipal`, `TokenBlacklist` |
| `exception/` | `ApiException`, `ApiExceptionHandler`, `ApiErrorWriter` |
| `controller/` | `AuthController`, `UserController`, `WalletController`, `PersonalTransactionController`, `WalletTransferController`, `BudgetController`, `SavingsGoalController`, `NotificationController`, `GroupExpenseController` (`/remind`), `ReportController`, `AdminController`, `ExchangeRateController`, `AiAdvisoryController` |
| `dto/` | `AccountDtos`, `PersonalFinanceDtos`, `BudgetAndSavingsDtos`, `NotificationDtos`, `ReportDtos`, `ReportExportFormat`, `AdminDtos`, `ExchangeRateDtos`, `AiAdvisoryDtos` |
| `entity/` | `PasswordResetToken`, `PersonalWallet`, `PersonalTransaction`, `TransactionAttachment`, `WalletTransfer`, `Budget`, `SavingsGoal`, `SavingsContribution`, `Notification`, `AdminAuditLog`, `ExchangeRate`, `AiAnalysis` (+ `entity/enums/*`) |
| `repository/` | `PasswordResetTokenRepository`, `PersonalWalletRepository`, `PersonalTransactionRepository`, `TransactionAttachmentRepository`, `WalletTransferRepository`, `BudgetRepository`, `SavingsGoalRepository`, `SavingsContributionRepository`, `NotificationRepository`, `AdminAuditLogRepository`, `ExchangeRateRepository`, `AiAnalysisRepository` |
| `service/` & `impl/` | `AccountServiceImpl`, `PersonalBalanceSupport`, `WalletServiceImpl`, `PersonalTransactionServiceImpl`, `WalletTransferServiceImpl`, `BudgetAndSavingsMath`, `BudgetServiceImpl`, `SavingsGoalServiceImpl`, `NotificationKeys`, `NotificationEmitter`, `NotificationServiceImpl`, `ReportAnalyticsMath`, `ReportExportSupport`, `ReportServiceImpl`, `AdminAuditSupport`, `AdminServiceImpl`, `ExchangeRateMath`, `ExchangeRateServiceImpl`, `AiAdvisoryEngine`, `HttpAiAdvisoryClient`, `AiRateLimiter`, `AiAdvisoryServiceImpl` |

---

## PA5 Team Hand-off Matrix

| Team Member & PA5 Tasks | What This Spec Kit Package Provides |
|---|---|
| **Ngô Thái Hòa (`PA5-05`, `PA5-08`)** | Exact FastAPI contract (`contracts/ai-service-api.yaml`: `POST /api/v1/advisory/analyze`, `X-Internal-Token`, `CAT_*`/`GOAL_*` anonymization, validation rules) and complete M1–M8 delta (`spec.md`, `plan.md`, `data-model.md`) to sync PA4→PA5 architecture docs. |
| **Nguyễn Phú Đạt (`PA5-13`, `PA5-14`)** | Complete REST OpenAPI contract (`contracts/backend-api.yaml`) for Mobile (`wallets`, `transactions` + 7s Undo, `transfers`, `budgets`, `savings-goals`, `notifications`, `reports`, `exchange-rates`, `ai/analyses`) and Admin Web (`auth/login` with `ADMIN_WEB`, `/api/v1/admin/**`, `/api/v1/admin/exchange-rates` per `UC-ADM-04 AF-03`). |
| **Vương Đắc Gia Khiêm (`PA5-16`, `PA5-17`, `PA5-18`)** | E2E verification scenarios & error-code/edge-case matrix (`quickstart.md`) for 50–60 QA test cases, plus Docker Compose env contract (`AI_SERVICE_URL`, `AI_SERVICE_TOKEN`, `AI_DAILY_LIMIT`). |
