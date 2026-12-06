# Tasks: Personal Finance, Budgeting, Savings, Reporting, System Administration & AI Financial Advisor (Build 3 / PA5)

> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Nguyen Le Duc Nhat (24120403)*

**Input**: Design documents from `specs/003-personal-finance-admin-ai/` (`spec.md`, `plan.md`, `data-model.md`, `contracts/backend-api.yaml`, `contracts/ai-service-api.yaml`, `quickstart.md`)  
**Prerequisites**: PA3 Auth (`V1`) & PA4 Group Expense (`V2`–`V3`) baseline on `main` (`66bb585`)

---

## Format: `[ID] [P?] [Milestone] Description with exact file path`

---

## Phase 1: Milestone M1 — Account, Session Management & Password Reset (`main` `c161248`)

- [x] T001 [M1] Create Flyway migration `V4__create_password_reset_tokens.sql` in `src/backend/src/main/resources/db/migration/V4__create_password_reset_tokens.sql`
- [x] T002 [M1] Implement `PasswordResetToken`, `PasswordResetTokenRepository`, `PasswordResetNotifier`, and `SmtpPasswordResetNotifier` in `src/backend/src/main/java/com/finsync/`
- [x] T003 [M1] Extend `AuthController`, `UserController`, `AccountDtos`, and `AccountServiceImpl` for `/auth/logout-all`, `/auth/sessions`, `/auth/sessions/{sessionId}`, `/auth/password/change`, `/auth/password/forgot`, `/auth/password/reset`, `ADMIN_WEB` login check, and extended `PATCH /users/me`
- [x] T004 [M1] Add `AccountValidationTests` and `AccountMilestone1ApiTests` in `src/backend/src/test/java/com/finsync/`

---

## Phase 2: Milestone M2 — Personal Wallets, Transactions (7s Undo) & Internal Transfers (`main` `77e7b25`)

- [x] T005 [M2] Create Flyway migration `V5__create_personal_finance_tables.sql` (`personal_wallets`, `personal_transactions`, `transaction_attachments`, `wallet_transfers`)
- [x] T006 [M2] Implement `WalletType`, `TransactionType`, `TransactionScope`, `PersonalWallet`, `PersonalTransaction`, `TransactionAttachment`, `WalletTransfer`, repositories, and `PersonalFinanceDtos`
- [x] T007 [M2] Implement `WalletController`, `PersonalTransactionController`, `WalletTransferController`, `WalletServiceImpl`, `PersonalTransactionServiceImpl`, `WalletTransferServiceImpl`, and `PersonalBalanceSupport` (7s Undo, attachments, `GROUP_MOVEMENT` linking, ascending UUID lock order)
- [x] T008 [M2] Add `PersonalBalanceMathTests` and `PersonalFinanceApiTests`

---

## Phase 3: Milestone M3 — Budgets, Savings Goals & §4.5 Guardrails (`main` `19142d9`)

- [x] T009 [M3] Create Flyway migration `V6__create_budget_and_savings_tables.sql` (`budgets`, `savings_goals`, `savings_contributions`)
- [x] T010 [M3] Implement `BudgetPeriodType`, `SavingsContributionType`, `Budget`, `SavingsGoal`, `SavingsContribution`, repositories, `BudgetAndSavingsDtos`, and `BudgetAndSavingsMath`
- [x] T011 [M3] Implement `BudgetController`, `SavingsGoalController`, `BudgetServiceImpl`, `SavingsGoalServiceImpl`, and enforce §4.5 reserve guardrails across `PersonalBalanceSupport`, `WalletServiceImpl`, `PersonalTransactionServiceImpl`, and `WalletTransferServiceImpl`
- [x] T012 [M3] Add `BudgetAndSavingsMathTests` and `BudgetAndSavingsApiTests`

---

## Phase 4: Milestone M4 — In-App Notifications & Live Debt Reminders (`main` `2309401`)

- [x] T013 [M4] Create Flyway migration `V7__create_notifications_table.sql` (`notifications`)
- [x] T014 [M4] Implement `NotificationType`, `Notification`, `NotificationRepository`, `NotificationDtos`, `NotificationKeys`, `NotificationEmitter`, `NotificationServiceImpl`, `NotificationController`, and `GroupExpenseController#remind`
- [x] T015 [M4] Wire `BUDGET_80`/`BUDGET_100` triggers in `BudgetServiceImpl`/`PersonalTransactionServiceImpl` and `SETTLEMENT_RECORDED` triggers in `DebtSettlementServiceImpl`
- [x] T016 [M4] Add `NotificationRulesTests` and `NotificationApiTests`

---

## Phase 5: Milestone M5 — Financial Reporting, MoM Analytics & Binary Export (`main` `dc06d15`)

- [x] T017 [M5] Add reporting queries in `PersonalTransactionRepository#findPersonalForReport` and `GroupExpenseRepository#findByGroupIdForReport`
- [x] T018 [M5] Implement `ReportController`, `ReportDtos`, `ReportExportFormat`, `ReportAnalyticsMath`, `ReportExportSupport` (pure JDK 21 PDF 1.4 & OOXML `.xlsx`), and `ReportServiceImpl`
- [x] T019 [M5] Add `ReportAnalyticsAndExportTests` and `ReportApiTests`

---

## Phase 6: Milestone M6 — System Administration, Live RBAC & Audit Logs (`main` `8986e9f`)

- [x] T020 [M6] Create Flyway migration `V8__create_admin_audit_logs_table.sql` (`admin_audit_logs`)
- [x] T021 [M6] Update `SessionValidator`, `JwtAuthenticationFilter`, and `SecurityConfig` for live PostgreSQL `ROLE_ADMIN` resolution
- [x] T022 [M6] Implement `AdminAuditAction`, `AdminAuditLog`, `AdminAuditLogRepository`, `AdminDtos`, `AdminAuditSupport`, `AdminServiceImpl`, and `AdminController` (`/api/v1/admin/**`)
- [x] T023 [M6] Add `AdminAuditSupportTests` and `AdminApiTests`

---

## Phase 7: Milestone M7 — AI Financial Advisor & FastAPI Bridge (`main` `c184ec6`)

- [x] T024 [M7] Create Flyway migration `V9__create_ai_analyses_table.sql` (`ai_analyses` — table `22/22` + `fk_notifications_ai_analysis`)
- [x] T025 [M7] Implement `AiAnalysisSource`, `AiAnalysis`, `AiAnalysisRepository`, `AiAdvisoryDtos`, `AiAdvisoryEngine`, `HttpAiAdvisoryClient` (30s timeout + 1 retry), `AiRateLimiter` (Redis Lua 5/day, fail-closed `503`), `AiAdvisoryServiceImpl`, and `AiAdvisoryController`
- [x] T026 [M7] Add `AiAdvisoryEngineTests` and `AiAdvisoryApiTests`

---

## Phase 8: Milestone M8 — Production Hardening, OpenAPI 3 & Full Live QA (`main` `b55f0b8`)

- [x] T027 [M8] Add `springdoc-openapi-starter-webmvc-ui:3.0.2` (`OpenApiConfig`, `SecurityConfig`, `application.properties`) and `AI_SERVICE_*` / `AI_DAILY_LIMIT` env passthrough in `docker-compose.yml`
- [x] T028 [M8] Stabilize Hibernate 7 JSON `@Version` dirty-checking on `AiAnalysis` via Jackson 3 `ObjectMapper` String serialization and `readOnly = true` Phase 1 `TransactionTemplate`
- [x] T029 [M8] Add `ProductionHardeningApiTests` and execute full `.\mvnw.cmd test` against live PostgreSQL 16 + Redis 7 (**56 / 56 PASS**, `0` failures, `0` errors)

---

## Phase 9: PA5 Integration, Reference Exchange Rates & Final QA Verification

- [x] T030 [PA5-Prep] Configure CORS in `SecurityConfig` for `src/admin-web`, add opt-in `AdminBootstrapRunner`, and create idempotent `scripts/seed-demo.ps1` (`main` `47438c8`, `61 / 61` PASS)
- [x] T034 [PA5-11] Add Flyway `V10__create_exchange_rates_table.sql` (`23/23` tables), `ExchangeRate`/`ExchangeRateRepository`/`ExchangeRateDtos`/`ExchangeRateMath`/`ExchangeRateServiceImpl`, `ExchangeRateController`, `/api/v1/admin/exchange-rates` in `AdminController`, `ExchangeRateMathTests`, and `AdminApiTests` coverage (`main` `df03cc6`, **`64 / 64` PASS**)
- [ ] T031 [PA5-05] Integrate live Python FastAPI microservice (`src/ai-service` on port `8001`) against `contracts/ai-service-api.yaml` and verify Gemini + `BASIC` fallback end-to-end
- [ ] T032 [PA5-13/14] Wire Mobile (`src/mobile/`) and Admin Web (`src/admin-web/`) clients against `contracts/backend-api.yaml`
- [ ] T033 [PA5-12/16/17] Execute 50–60 manual functional QA test cases (including Spec Kit refined PA3/PA4 cases, `UC6` exchange rates, and AI Advisor `UC5`), log defects in Bug Report, and fix any Backend bugs discovered
