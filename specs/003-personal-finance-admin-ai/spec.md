# Feature Specification: Personal Finance, Budgeting, Savings, Reporting, System Administration & AI Financial Advisor (Build 3 / PA5)

> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Nguyen Le Duc Nhat (24120403)*

**Feature Branch**: `003-personal-finance-admin-ai` (`main` Milestones M1–M8)  
**Created**: `2026-12-06`  
**Status**: `Implemented & Verified (64/64 Live Tests PASS)`  
**Sprint**: `Sprint 5 / PA5-2026 (Build 3 & Production Hardening)`  
**Selected Functional Groups**:
1. **Authentication, Sessions & Profile Extensions** *(Milestone M1 — Functional Groups 1 & 2)*
2. **Wallet & Personal Account Management, Personal Transactions & Internal Transfers** *(Milestone M2 — Functional Groups 3 & 4)*
3. **Budget Planning, Savings Goals & §4.5 Reserve Guardrails** *(Milestone M3 — Functional Groups 7 & 9)*
4. **In-App Notifications & Live Debt Reminders** *(Milestone M4)*
5. **Financial Reporting, MoM Analytics & Binary PDF/Excel Export** *(Milestone M5 — Functional Group 8)*
6. **System Administration, Live RBAC & Immutable Audit Logs** *(Milestone M6 — Functional Group 10)*
7. **AI Financial Advisor & PII-Stripped FastAPI Bridge** *(Milestone M7 — Standalone AI Feature)*

> **v1.0 + PA5 Reference Exchange Rates Alignment (`exchange_rates` — `V10`):** Per `database_design.md` (Final v1.0, 22 tables), `VND` and `USD` remain strictly segregated across personal wallets, budgets, savings goals, reports, and AI analyses with zero automatic ledger conversion. To fulfill `PA/PA2/report.md`, `PA/PA3` (`UC-ADM-04 AF-03`), and `PA5_Task_Assignment.md` (`PA5-11`, `PA5-14`, `UC6`), Flyway `V10` adds an append-only `exchange_rates` table strictly for Admin-maintained reference rates (`USD/VND`) and read-only display conversion (`/api/v1/exchange-rates/**`, `/api/v1/admin/exchange-rates`), without modifying historical debts or ledger balances.

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Password Reset, Active Session Management, Admin Web Login & Extended Profile (Priority: P1)

As an authenticated or locked-out FinSync user (or Administrator signing into the Admin Web portal), I want to list and revoke active sessions, log out all devices, change or reset my password via one-time tokens, enforce `ADMIN_WEB` role checks, and configure my default currency, IANA time zone, and avatar key so that account access stays secure and personalized.

**Why this priority**: Account recovery, multi-device session revocation, and strict `ADMIN_WEB` role separation are mandatory prerequisites before exposing personal financial ledgers and system-wide administrative actions.

**Independent Test**: Verify via `AccountValidationTests` and `AccountMilestone1ApiTests`: request a password reset (`POST /auth/password/forgot`), confirm password reset with a valid one-time token (`POST /auth/password/reset`) revoking all sessions and remaining reset tokens, verify `ADMIN_WEB` login rejects standard `USER` accounts (`403 ADMIN_REQUIRED`), list and revoke individual sessions (`GET /auth/sessions`, `DELETE /auth/sessions/{sessionId}`), invoke `POST /auth/logout-all`, and patch `defaultCurrency`, `timeZone`, and `avatarKey` via `PATCH /users/me`.

**Acceptance Scenarios**:

1. **Given** a registered `ACTIVE` user, **When** they request a password reset (`POST /api/v1/auth/password/forgot`), **Then** the system creates a hashed one-time token in `password_reset_tokens` (`V4`) with `expires_at > created_at` and returns `202 Accepted` without leaking account existence.
2. **Given** an unconsumed, unrevoked, unexpired reset token, **When** submitted to `POST /api/v1/auth/password/reset`, **Then** the system locks the token row, updates `password_hash`, sets `consumed_at`, revokes all remaining reset tokens and all `auth_sessions` of that user in one transaction, and returns `204 No Content`.
3. **Given** an authenticated user with multiple active `auth_sessions`, **When** they call `GET /api/v1/auth/sessions`, `DELETE /api/v1/auth/sessions/{sessionId}`, or `POST /api/v1/auth/logout-all`, **Then** revoked sessions and their associated JWTs are immediately rejected across protected endpoints.
4. **Given** a login request with `clientType = ADMIN_WEB`, **When** the account has `role = USER`, **Then** `POST /api/v1/auth/login` rejects the request with `403 ADMIN_REQUIRED`.
5. **Given** an authenticated user updating their profile via `PATCH /api/v1/users/me` with valid `version`, `defaultCurrency` (`VND` or `USD`), `timeZone` (valid IANA zone), and `avatarKey`, **Then** the server persists the normalized fields and enforces optimistic locking (`409 PROFILE_VERSION_CONFLICT` on stale `version`).

---

### User Story 2 - Personal Wallets, Transactions (7s Undo & Group Movement Linking) & Internal Transfers (Priority: P1)

As a registered FinSync user, I want to create multi-currency personal bookkeeping wallets, record income/expense transactions with receipt attachment metadata, edit or soft-delete with a 7-second Undo window, optionally link group expenses/settlements/fund entries as `GROUP_MOVEMENT` rows without double-counting personal spending, and transfer funds between same-currency wallets so that my net worth and cashflow stay accurate.

**Why this priority**: Personal wallets and ledger entries form the single source of truth for net worth, budget consumption, savings capacity, cashflow reports, and AI advisory inputs.

**Independent Test**: Verify via `PersonalBalanceMathTests` and `PersonalFinanceApiTests`: create `CASH` and `CREDIT_CARD` wallets (verifying negative opening balance allowed only for `CREDIT_CARD`), record `PERSONAL` transactions, delete and execute `/undo` within 7 seconds vs after expiry (`409 UNDO_WINDOW_EXPIRED`), attach receipt metadata, create a `GROUP_MOVEMENT` transaction linked to a `groupExpenseId`/`settlementId`/`groupFundEntryId` (confirming max 1 active row per user per source across all wallets), and execute an internal transfer (`POST /transfers`) with `requestId` idempotency.

**Acceptance Scenarios**:

1. **Given** an authenticated user, **When** they create a wallet (`CASH`, `BANK`, `CREDIT_CARD`, or `E_WALLET`), **Then** negative `openingBalance` is permitted only when `type = CREDIT_CARD`, `VND` rejects fractional decimals (`422` / `400`), `USD` allows up to 2 decimals, and `GET /api/v1/wallets` computes `currentBalance`, `reservedBalance`, `availableBalance`, and `netWorthByCurrency` separated by `VND` and `USD`.
2. **Given** a wallet with existing transactions, transfers, or savings contributions, **When** the owner attempts to change its `currencyCode` via `PATCH /api/v1/wallets/{walletId}`, **Then** the system rejects the change with `409 CURRENCY_IMMUTABLE`.
3. **Given** an active `PERSONAL` transaction, **When** deleted via `DELETE /api/v1/transactions/{transactionId}`, **Then** `deleted_at` is set to server time and `undo_expires_at = deleted_at + 7s`; calling `POST /api/v1/transactions/{transactionId}/undo` before expiry restores the row (`200 OK`), while calling after expiry fails with `409 UNDO_WINDOW_EXPIRED`.
4. **Given** a user participating in a `MEMBERS` group expense (as payer), a `settlement` (as payer or receiver), or a `CONTRIBUTION`/`REFUND` group fund entry, **When** they link it via `POST /api/v1/transactions` with `scope = GROUP_MOVEMENT`, **Then** the system acquires locks in §4.5 order (`groups -> users -> wallets`), forces `categoryId = NULL` and exact matching `type`/`amount`/`transactionDate`, and rejects any second active `GROUP_MOVEMENT` for the same `(user, source)` across all wallets (`409 DUPLICATE_GROUP_MOVEMENT`).
5. **Given** two active wallets owned by the same user in the same currency, **When** transferring funds via `POST /api/v1/transfers` with `requestId`, **Then** the system locks both wallets in ascending UUID order, checks `availableBalance >= amount`, enforces `requestId` + `requestHash` idempotency, and persists the transfer atomically.

---

### User Story 3 - Budgets (`WEEKLY`/`MONTHLY`), Savings Goals & Cross-Module §4.5 Reserve Guardrails (Priority: P1)

As a FinSync user, I want to define weekly or monthly expense budgets per category with uncapped usage percentages and transaction drilldown, create savings goals backed by `ALLOCATE`/`RELEASE` wallet reservations without generating fake income/expense transactions, and be prevented from overdrawing funds reserved for savings goals.

**Why this priority**: Budgets and savings goals enforce proactive financial discipline; §4.5 reserve guardrails prevent logical overdrafts across wallets, transactions, transfers, and archives.

**Independent Test**: Verify via `BudgetAndSavingsMathTests` and `BudgetAndSavingsApiTests`: create `WEEKLY` (Mon–Sun) and `MONTHLY` (1st–end) budgets, confirm `spentAmount` and `/transactions` drilldown include only non-deleted `scope = PERSONAL` `EXPENSE` rows (excluding `GROUP_MOVEMENT`), verify uncapped `usagePercent > 100` and `alertLevel` (`OK`/`WARNING`/`EXCEEDED`), allocate and release savings reserves on a wallet, and verify that creating an expense, reducing `openingBalance`, transferring out, deleting an income, or undoing an expense below `reservedBalance` fails with `422 SAVINGS_RESERVE_EXCEEDED`.

**Acceptance Scenarios**:

1. **Given** an active `EXPENSE` category, currency, `periodType` (`WEEKLY` or `MONTHLY`), and `referenceDate`, **When** creating a budget via `POST /api/v1/budgets`, **Then** `WEEKLY` normalizes to Monday–Sunday and `MONTHLY` normalizes to 1st–last day of month, enforcing `UNIQUE(user_id, category_id, currency_code, period_type, period_start)` (`409 BUDGET_ALREADY_EXISTS`).
2. **Given** an active budget and both `PERSONAL` expenses and `GROUP_MOVEMENT` outflows in the same period, **When** reading `GET /api/v1/budgets/{budgetId}` or `GET /api/v1/budgets/{budgetId}/transactions`, **Then** `spentAmount` sums strictly non-deleted `scope = PERSONAL` `EXPENSE` entries, and `usagePercent` is uncapped (`> 100.00` when exceeded).
3. **Given** an active `SavingsGoal` and same-user, same-currency `PersonalWallet`, **When** recording `ALLOCATE` via `POST /api/v1/savings-goals/{goalId}/contributions`, **Then** the system locks `users -> personal_wallets -> savings_goals`, enforces `amount <= walletAvailableBalance`, records an append-only `SavingsContribution` without inserting `personal_transactions`, and updates `reservedBalance` and `progressPercent`.
4. **Given** a wallet with `reservedBalance > 0`, **When** any operation (new `EXPENSE`, transaction update, income delete, expense undo, `openingBalance` reduction, or `WalletTransfer`) would cause `newWalletBalance < reservedBalance`, **Then** the operation is rejected (`422 SAVINGS_RESERVE_EXCEEDED` / `422 INSUFFICIENT_WALLET_BALANCE`), and archiving the wallet (`409 WALLET_HAS_SAVINGS_RESERVE`) or goal (`409 SAVINGS_GOAL_HAS_RESERVE`) is blocked until net reserved balance reaches `0`.

---

### User Story 4 - In-App Notifications & Live Debt Reminders (Priority: P1)

As a FinSync user, I want to receive deduplicated in-app alerts when my budgets reach 80% or 100%, when group settlements are recorded, when AI analyses complete, and when group members remind me of an unpaid debt (using live recalculated net balances), and mark notifications as read.

**Why this priority**: Timely alerts turn passive bookkeeping into actionable guidance while deduplication prevents alert spam during repeated edits or retries.

**Independent Test**: Verify via `NotificationRulesTests` and `NotificationApiTests`: trigger `BUDGET_80` (`budget:{id}:80`) and `BUDGET_100` (`budget:{id}:100`) via expense creation/budget updates, verify `SETTLEMENT_RECORDED` (`settlement:{id}`) on `POST /settlements`, send `POST /groups/{groupId}/expenses/{expenseId}/remind` verifying live net-balance recomputation and once-per-day recipient-timezone dedup (`debt:{expenseId}:{yyyy-MM-dd}` returning `409 REMINDER_ALREADY_SENT_TODAY`), and mark single/all notifications read.

**Acceptance Scenarios**:

1. **Given** a personal expense create/update/undo or budget limit update pushing usage to `>= 80%` or `>= 100%`, **When** the transaction commits, **Then** `NotificationEmitter` inserts deduplicated `BUDGET_80` (`budget:{id}:80`) and/or `BUDGET_100` (`budget:{id}:100`) rows idempotently within the same transaction.
2. **Given** a `CONFIRMED` settlement recorded via `POST /api/v1/groups/{groupId}/settlements`, **When** committed, **Then** `SETTLEMENT_RECORDED` notifications (`settlement:{id}`) are emitted to eligible registered counterparties.
3. **Given** an active registered group member triggering `POST /api/v1/groups/{groupId}/expenses/{expenseId}/remind`, **When** `fundingSource = MEMBERS` and debtor members have live positive net debt owed, **Then** `DEBT_REMINDER` notifications are emitted using dedup key `debt:{expenseId}:{yyyy-MM-dd}` in each recipient's `users.time_zone`, skipping or rejecting duplicates on the same local date.
4. **Given** a user calling `GET /api/v1/notifications`, `POST /api/v1/notifications/{notificationId}/read`, and `POST /api/v1/notifications/read-all`, **Then** `unreadCount` and `readAt` update strictly for records owned by the authenticated user.

---

### User Story 5 - Financial Reporting, Month-over-Month Analytics & Binary PDF/Excel Export (Priority: P1)

As a FinSync user, I want to inspect personal cashflow series and category breakdowns segregated by currency, compare month-over-month (`MoM`) growth rates (with `null` growth when prior month is `0`), view consolidated group expense & fund summaries, and download formatted `.pdf` and `.xlsx` reports.

**Why this priority**: Reporting satisfies Functional Group 8 and demonstrates real, auditable multi-currency and group analytics without external reporting dependencies.

**Independent Test**: Verify via `ReportAnalyticsAndExportTests` and `ReportApiTests`: query `GET /reports/personal/cashflow` confirming `GROUP_MOVEMENT` rows are excluded and `VND`/`USD` are segregated; query `GET /reports/personal/mom` verifying JSON `null` for `incomeGrowthPercent`/`expenseGrowthPercent` when previous month equals `0`; query `GET /reports/groups/{groupId}/summary` confirming `MEMBERS` + `GROUP_FUND` + fund ledger + settlements match; and download `.pdf` (`%PDF-1.4` header) and `.xlsx` (valid ZIP/OOXML workbook) from both `/export` endpoints.

**Acceptance Scenarios**:

1. **Given** personal transactions across `PERSONAL` and `GROUP_MOVEMENT` scopes in both `VND` and `USD`, **When** calling `GET /api/v1/reports/personal/cashflow`, **Then** only non-deleted `scope = PERSONAL` entries are aggregated, returned in separate `CurrencyCashflowReport` blocks per currency.
2. **Given** a month with zero prior-month income or category spend, **When** calling `GET /api/v1/reports/personal/mom`, **Then** the growth rate field is serialized as JSON `null` rather than dividing by zero or returning `0%` / `100%`.
3. **Given** a group with `MEMBERS` and `GROUP_FUND` expenses, fund contributions/refunds, and settlements, **When** calling `GET /api/v1/reports/groups/{groupId}/summary`, **Then** totals, category shares, fund balance, and per-member net balances reconcile with live group ledgers.
4. **Given** valid parameters with `format = PDF` or `format = XLSX` on `/reports/personal/export` or `/reports/groups/{groupId}/export`, **When** requested, **Then** `ReportExportSupport` streams a zero-dependency valid PDF 1.4 or multi-sheet OOXML `.xlsx` attachment with `Cache-Control: no-store`.

---

### User Story 6 - System Administration, Live RBAC & Immutable Audit Logs (Priority: P1)

As a FinSync Administrator using the Admin Web portal, I want to search users, lock or unlock user accounts with immediate session revocation, create/update/archive/restore default system categories, inspect non-private aggregate telemetry, and filter immutable audit logs so that platform governance is transparent and tamper-evident.

**Why this priority**: Functional Group 10 requires strict role enforcement (`ROLE_ADMIN`) and instant account lock propagation across active JWTs and refresh tokens without exposing private user transaction details.

**Independent Test**: Verify via `AdminAuditSupportTests`, `AdminApiTests`, and `ProductionHardeningApiTests`: confirm standard `USER` JWTs receive `403 FORBIDDEN` on `/api/v1/admin/**`; lock a user with mandatory reason and verify all active `auth_sessions` are revoked (`< 2s` SLA in `ProductionHardeningApiTests`) and subsequent user API requests fail (`403 ACCOUNT_LOCKED`); unlock the user confirming old refresh tokens remain revoked; create, update, archive, and restore a category (`@Version`); and verify `admin_audit_logs` records `before_data` and `after_data` atomically.

**Acceptance Scenarios**:

1. **Given** an authenticated `ADMIN` user (`SessionValidator` loads live `UserRole` from PostgreSQL on every request), **When** calling `/api/v1/admin/**`, **Then** access is granted; any `USER` role receives `403 FORBIDDEN`.
2. **Given** an `ADMIN` locking a non-self `ACTIVE` user via `POST /api/v1/admin/users/{userId}/lock` with non-blank `reason`, **When** committed, **Then** `users.status` becomes `LOCKED`, all `auth_sessions` are revoked inside the same transaction (locking `users` rows in ascending UUID order to avoid deadlocks), and an `AdminAuditLog` entry (`USER_LOCK`) is persisted atomically.
3. **Given** a `LOCKED` user unlocked via `POST /api/v1/admin/users/{userId}/unlock`, **When** committed, **Then** `users.status` returns to `ACTIVE`, `USER_UNLOCK` is audited, and previously revoked refresh tokens remain unusable.
4. **Given** an `ADMIN` managing system categories (`POST`, `PATCH`, `POST .../archive`, `POST .../restore`), **When** committed, **Then** optimistic `@Version` and case-insensitive `(type, lower(name))` uniqueness are enforced, existing historical references remain intact, and `admin_audit_logs` captures `before_data` and `after_data`.
5. **Given** an `ADMIN` viewing `GET /api/v1/admin/telemetry`, **Then** only aggregate counts (`totalUsers`, `activeSessions`, `totalGroups`, etc.) are returned — never private transaction amounts, notes, or attachments.
6. **Given** an `ADMIN` updating reference currency rates via `POST` or `PUT /api/v1/admin/exchange-rates` (`baseCurrency`, `targetCurrency`, `rate > 0`, `source`), **Then** the system appends an immutable timestamped row to `exchange_rates` (`V10`) preserving prior history, exposes the latest rate via `GET /api/v1/exchange-rates`, and serves reference display conversions via `GET /api/v1/exchange-rates/convert` (including inverse pairs) without altering segregated `VND`/`USD` ledgers.

---

### User Story 7 - AI Financial Advisor, PII Anonymization Bridge, Rate Limiter & Budget Application (Priority: P1)

As a FinSync user, I want the AI Financial Advisor to analyze my prior month's personal and group spending against up to 3 baseline months without leaking my personal identity or free-text notes to external LLMs, fall back deterministically if the AI service is unavailable, respect daily quota limits, and let me selectively edit and apply suggested monthly budgets.

**Why this priority**: The AI Financial Advisor is FinSync's flagship differentiator (`PA5` mandatory tested feature) and introduces table `22/22` (`ai_analyses`) with strict privacy (`BR-AI-01`), quota, concurrency, and transactional safety rules.

**Independent Test**: Verify via `AiAdvisoryEngineTests`, `AiAdvisoryApiTests`, and `ProductionHardeningApiTests`: test `AiAdvisoryEngine.anonymizeForExternalAi` verifying zero user/group/category/goal names, notes, or UUIDs appear in outbound payload (`CAT_*`/`GOAL_*` aliases only); test `HttpAiAdvisoryClient` fallback to `source = BASIC` when unconfigured or timing out; verify Redis Lua rate limiter returns `429 AI_RATE_LIMIT_EXCEEDED` after 5 requests/day and fails closed (`503 AI_RATE_LIMIT_UNAVAILABLE`) when Redis is unreachable; test partial `MONTHLY` budget apply requiring `overIncomeConfirmed = true` when exceeding `income_baseline`, rejecting stale `analysisVersion`/`generationNumber`/`expectedBudgetVersion` (`409`), and verifying `requestId` idempotency in `application_history`.

**Acceptance Scenarios**:

1. **Given** a user requesting `POST /api/v1/ai/analyses` for `month` (`YYYY-MM`), **When** `regenerate = false` and an analysis already exists for `(user_id, analysis_month)`, **Then** the cached `AiAnalysisResponse` is returned without consuming daily AI quota.
2. **Given** a generation or regeneration request with zero prior-month personal or group financial activity, **When** prepared, **Then** the system rejects creation with `422 INSUFFICIENT_FINANCIAL_DATA` instead of fabricating empty insights.
3. **Given** valid financial activity, **When** `generateOrGetAnalysis` runs, **Then** Phase 1 reads snapshot data in a short read-only transaction (no DB lock held during external HTTP), consumes 1 daily Redis Lua quota token (max `5`/day per user timezone; `503` if Redis is down), sends strictly anonymized `CAT_*` / `GOAL_*` metrics to `POST /api/v1/advisory/analyze` (30s timeout, 1 retry), validates external output aliases/currency scale/income cap (falling back to `BASIC` if invalid or unreachable), persists `ai_analyses` in Phase 2 while checking `generation_number` / `version`, and emits `AI_READY` (`ai:{analysisId}:{generationNumber}`).
4. **Given** a user selectively confirming suggested monthly budgets via `POST /api/v1/ai/analyses/{analysisId}/apply`, **When** total applied limits exceed `income_baseline` without `overIncomeConfirmed = true`, **Then** the backend returns `422 OVER_INCOME_CONFIRMATION_REQUIRED`; when confirmed and versions match, all selected `MONTHLY` budgets are upserted atomically alongside a new `application_history` entry keyed by `requestId` (idempotent on retries).

---

### Edge Cases

- **Hibernate 7 JSON `@Version` dirty-check**: `AiAnalysis` stores `input_snapshot`, `result`, and `application_history` as serialized `String` JSON columns (`@JdbcTypeCode(SqlTypes.JSON)`) in Phase 2 so Phase 1 read-only queries never trigger spurious optimistic lock increments.
- **Concurrent Wallet Transfers & Savings Allocations**: Covered by `ProductionHardeningApiTests` — locking `users` then `personal_wallets` in ascending UUID order guarantees total withdrawn/allocated amounts never exceed balance/available balance under concurrent threads.
- **Currency Scale Rejection**: `MoneyValidation` rejects fractional `VND` (e.g. `1000.5`) and `> 2` decimal `USD` (e.g. `10.123`) before PostgreSQL `NUMERIC(19,2)` rounding occurs.
- **Locked Account Mid-Session**: `SessionValidator` queries live `users.status` and `users.role` on every authenticated API request so locking a user blocks existing JWTs immediately (`403 ACCOUNT_LOCKED`), not only at token refresh time.

---

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST support `POST /auth/password/forgot`, `POST /auth/password/reset` (atomic token consumption + full session revocation), `POST /auth/password/change`, `GET /auth/sessions`, `DELETE /auth/sessions/{sessionId}`, and `POST /auth/logout-all`.
- **FR-002**: `POST /auth/login` with `clientType = ADMIN_WEB` MUST require `UserRole.ADMIN` (`403 ADMIN_REQUIRED`), and `PATCH /users/me` MUST validate `version`, `defaultCurrency`, `timeZone` (IANA), and `avatarKey`.
- **FR-003**: System MUST manage `PersonalWallet` CRUD, archive/unarchive, currency immutability once referenced, negative opening balances only for `CREDIT_CARD`, and currency-segregated Net Worth (`VND` and `USD`).
- **FR-004**: System MUST support `PersonalTransaction` CRUD with `@Version`, soft-delete (`deleted_at` + 7s `undo_expires_at`), attachment metadata CRUD, and `GROUP_MOVEMENT` linking limited to at most 1 active row per `(user, group source)` across all wallets.
- **FR-005**: System MUST support same-owner, same-currency `WalletTransfer` creation under ascending UUID wallet locking, `availableBalance >= amount` validation, and `requestId` + `requestHash` idempotency.
- **FR-006**: System MUST manage `Budget` (`WEEKLY` Mon–Sun, `MONTHLY` 1st–end) with active `EXPENSE` category enforcement, uncapped usage %, `OK`/`WARNING`/`EXCEEDED` levels, and drilldown restricted to non-deleted `scope = PERSONAL` `EXPENSE` transactions.
- **FR-007**: System MUST manage `SavingsGoal` CRUD and append-only `ALLOCATE`/`RELEASE` contributions without generating `personal_transactions`, enforcing §4.5 reserve guardrails across all balance-reducing personal operations and archives.
- **FR-008**: System MUST emit deduplicated in-app `Notification` records for `BUDGET_80`, `BUDGET_100`, `SETTLEMENT_RECORDED`, `AI_READY`, and `DEBT_REMINDER` (recomputing live net debt and enforcing daily recipient-timezone dedup).
- **FR-009**: System MUST provide `/api/v1/reports/personal/cashflow`, `/api/v1/reports/personal/mom` (`null` growth when previous period is `0`), `/api/v1/reports/groups/{groupId}/summary`, and zero-dependency `.pdf` / `.xlsx` exports.
- **FR-010**: System MUST provide `/api/v1/admin/**` gated by live DB `ROLE_ADMIN` for user lock/unlock (instant session revocation), category management, non-private aggregate telemetry, immutable `admin_audit_logs`, and append-only reference `exchange_rates` management (`GET/POST/PUT /api/v1/admin/exchange-rates`), plus authenticated reference lookup/conversion (`/api/v1/exchange-rates`, `/api/v1/exchange-rates/convert`).
- **FR-011**: System MUST provide `/api/v1/ai/analyses/**` enforcing PII anonymization (`CAT_*`/`GOAL_*`), 30s timeout + 1 retry + `BASIC` fallback, fail-closed Redis Lua 5/day rate limiting, and idempotent partial `MONTHLY` budget application.

### Non-Functional & Security Requirements

- **NFR-001 (No Direct Bank Integration)**: System strictly performs manual bookkeeping; zero bank credentials, card PINs, or payment gateway secrets are stored or processed.
- **NFR-002 (PII Isolation in External AI Calls)**: Outbound HTTP payloads from `HttpAiAdvisoryClient` MUST contain only numeric aggregates and `CAT_*`/`GOAL_*` aliases (`BR-AI-01`).
- **NFR-003 (Fail-Closed Security & Rate Limiting)**: Unavailable Redis MUST return `503 AUTH_SERVICE_UNAVAILABLE` on authenticated routes and `503 AI_RATE_LIMIT_UNAVAILABLE` on AI generation routes.
- **NFR-004 (Database Integrity)**: All 23 tables MUST validate cleanly under Hibernate `ddl-auto=validate` and Flyway `V1`–`V10` with `ON DELETE RESTRICT ON UPDATE RESTRICT`.

---

## Success Criteria *(mandatory)*

- **SC-001**: Full Maven suite (`.\mvnw.cmd test`) passes **64 / 64 tests** (`0` failures, `0` errors) across 11 unit test classes and 13 `@SpringBootTest` suites against live PostgreSQL 16 and Redis 7.
- **SC-002**: Flyway migrations `V1`–`V10` provision all **23 / 23** tables (`22` core `database_design.md` v1.0 tables + `exchange_rates`) with zero custodial card/PIN columns (`ProductionHardeningApiTests`).
- **SC-003**: SpringDoc OpenAPI `3.0.2` serves `/v3/api-docs` and `/swagger-ui.html` covering every endpoint across Auth, Users, Wallets, Transactions, Transfers, Groups, Settlements, Budgets, Savings Goals, Notifications, Reports, Admin, and AI Advisor.
- **SC-004**: Admin user lock revokes active sessions and blocks subsequent protected requests in `< 2 seconds` (`ProductionHardeningApiTests`).
