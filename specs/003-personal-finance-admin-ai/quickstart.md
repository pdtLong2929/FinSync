# Quickstart, E2E Verification & QA Matrix (Build 3 / PA5)

> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Nguyen Le Duc Nhat (24120403)*

This guide covers starting the FinSync Backend API, inspecting live OpenAPI documentation, running the automated test suite, and executing manual QA verification across Milestones M1–M8 (`http://localhost:8080/api/v1`).

---

## 1. Startup & OpenAPI Inspection

1. Start PostgreSQL 16 and Redis 7 (and optionally `backend`):
   ```powershell
   docker compose up -d postgres redis
   ```
2. Run pure unit tests (no Docker required, from `src/backend/`):
   ```powershell
   .\mvnw.cmd test -Dtest="ExpenseSplitCalculatorTests,DebtSimplificationEngineTests,AccountValidationTests,PersonalBalanceMathTests,BudgetAndSavingsMathTests,NotificationRulesTests,ReportAnalyticsAndExportTests,AdminAuditSupportTests,AiAdvisoryEngineTests,AdminBootstrapTests,ExchangeRateMathTests"
   ```
3. Run full live suite (`64 / 64 PASS` on PostgreSQL 16 + Redis 7, from `src/backend/`):
   ```powershell
   .\mvnw.cmd test
   ```
4. Inspect live API documentation when Backend is running:
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - OpenAPI JSON: `http://localhost:8080/v3/api-docs`

---

## 2. End-to-End Verification Scenarios (M1–M7)

### Scenario 1: Sessions, Password Reset & Extended Profile (`M1`)
1. `POST /api/v1/auth/login` with `clientType = "ADMIN_WEB"` as a `USER` role -> **Expected `403 ADMIN_REQUIRED`**.
2. `GET /api/v1/auth/sessions` -> lists active sessions with `current = true` on caller's session.
3. `PATCH /api/v1/users/me` with `{"version": 0, "defaultCurrency": "VND", "timeZone": "Asia/Ho_Chi_Minh"}` -> **`200 OK`** (`409 PROFILE_VERSION_CONFLICT` if `version` is stale).
4. `POST /api/v1/auth/password/reset` with valid token -> **`204 No Content`**; prior access/refresh tokens immediately fail (`401`).

### Scenario 2: Wallets, 7-Second Undo & Group Movement (`M2`)
1. `POST /api/v1/wallets` with `type = "CASH"`, `openingBalance = -1000` -> **`422`** (negative opening balance only allowed for `CREDIT_CARD`).
2. `POST /api/v1/wallets` with `type = "CASH"`, `currencyCode = "VND"`, `openingBalance = 5000000` -> **`201 Created`**.
3. `POST /api/v1/transactions` with `amount = 1000.5` on `VND` wallet -> **`422`** (`VND` rejects fractional decimals).
4. `DELETE /api/v1/transactions/{id}` -> **`200 OK`** with `undoExpiresAt = deletedAt + 7s`; `POST .../undo` within 7s -> **`200 OK`**, after 7s -> **`409 UNDO_WINDOW_EXPIRED`**.
5. `POST /api/v1/transactions` with `scope = "GROUP_MOVEMENT"` and `groupExpenseId` (where caller is payer) -> **`201 Created`**; creating a second active `GROUP_MOVEMENT` for the same source on any wallet -> **`409 DUPLICATE_GROUP_MOVEMENT`**.

### Scenario 3: Budgets, Savings Goals & §4.5 Reserve Guardrails (`M3`)
1. `POST /api/v1/budgets` (`periodType = "MONTHLY"`, `referenceDate = "2026-10-15"`, `limitAmount = 2000000`) -> normalizes to `2026-10-01`..`2026-10-31`.
2. `POST /api/v1/savings-goals` (`targetAmount = 5000000`) + `POST .../contributions` (`type = "ALLOCATE"`, `amount = 4500000` on `5000000` wallet) -> `availableBalance` becomes `500000.00`.
3. Attempt `POST /api/v1/transactions` (`EXPENSE`, `600000`) or `POST /api/v1/transfers` (`600000`) -> **`422 SAVINGS_RESERVE_EXCEEDED`** / **`422 INSUFFICIENT_WALLET_BALANCE`**.
4. Attempt `POST /api/v1/wallets/{walletId}/archive` while `reservedBalance > 0` -> **`409 WALLET_HAS_SAVINGS_RESERVE`**.

### Scenario 4: In-App Notifications & Debt Reminders (`M4`)
1. Record a personal expense bringing budget usage to `85%` -> `GET /api/v1/notifications?unreadOnly=true` contains `BUDGET_80` (`dedupKey = budget:{id}:80`).
2. Push usage to `110%` -> contains `BUDGET_100` (`budget:{id}:100`), never duplicated on repeated edits.
3. `POST /api/v1/groups/{groupId}/expenses/{expenseId}/remind` twice in the same day -> first succeeds, second returns **`409 REMINDER_ALREADY_SENT_TODAY`** (or `skippedAlreadySentCount` when broadcasting).

### Scenario 5: Reporting & Binary Exports (`M5`)
1. `GET /api/v1/reports/personal/mom?month=2026-10` when `2026-09` had `0` spending -> `expenseGrowthPercent` is JSON `null`.
2. `GET /api/v1/reports/personal/export?fromDate=2026-10-01&toDate=2026-10-31&format=PDF` -> `Content-Type: application/pdf`, bytes start with `%PDF-1.4`.
3. `GET /api/v1/reports/groups/{groupId}/export?format=XLSX` -> valid OOXML `.xlsx` ZIP workbook (`PK\x03\x04`).

### Scenario 6: System Administration & Instant Revocation (`M6`)
1. Call `GET /api/v1/admin/users` as `USER` -> **`403 FORBIDDEN`**.
2. Call `POST /api/v1/admin/users/{userId}/lock` with `{"reason": "Suspicious activity"}` as `ADMIN` -> **`200 OK`**; locked user's existing JWT fails immediately (`403 ACCOUNT_LOCKED`, verified `< 2s`).
3. Call `POST /api/v1/admin/users/{userId}/unlock` -> **`200 OK`**, while previously revoked refresh tokens remain rejected (`401`).
4. Call `POST /api/v1/admin/exchange-rates` (`{"baseCurrency":"USD","targetCurrency":"VND","rate":25450}`) as `ADMIN` -> **`201 Created`** (`403` for `USER`), preserving append-only history; `GET /api/v1/exchange-rates/convert?from=USD&to=VND&amount=10` returns `"254500.00"`.

### Scenario 7: AI Financial Advisor & Quota/Over-Income Guardrails (`M7`)
1. `POST /api/v1/ai/analyses` with `{"month": "2026-11", "regenerate": false}` when prior month has zero activity -> **`422 INSUFFICIENT_FINANCIAL_DATA`**.
2. With real prior-month transactions, call `POST /api/v1/ai/analyses` -> returns `AiAnalysisResponse` (`source = AI` when FastAPI `port 8001` responds validly, or `source = BASIC` fallback); triggers `AI_READY` notification.
3. Call `POST /api/v1/ai/analyses` with `regenerate = true` 6 times on the same user local date -> 6th call returns **`429 AI_RATE_LIMIT_EXCEEDED`** (or **`503 AI_RATE_LIMIT_UNAVAILABLE`** if Redis is stopped).
4. `POST /api/v1/ai/analyses/{id}/apply` with total budget limits `> income_baseline` and `overIncomeConfirmed = false` -> **`422 OVER_INCOME_CONFIRMATION_REQUIRED`**; retry with `overIncomeConfirmed = true` -> **`200 OK`** and `requestId` recorded idempotently in `applicationHistory`.

---

## 3. QA Error-Code & Edge-Case Matrix (For `PA5-16` / `PA5-17`)

| HTTP | Error Code | Trigger Condition |
|---:|---|---|
| `400` | `VALIDATION_ERROR` | Missing required field, unknown JSON property (`fail-on-unknown-properties=true`), invalid enum/UUID |
| `401` | `UNAUTHORIZED` | Missing, expired, tampered, or blacklisted Bearer JWT / revoked session |
| `403` | `FORBIDDEN` / `ADMIN_REQUIRED` / `ACCOUNT_LOCKED` | Non-admin on `/api/v1/admin/**`, non-admin `ADMIN_WEB` login, or locked account mid-session |
| `404` | `EXCHANGE_RATE_NOT_FOUND` | Reference conversion requested for an unconfigured currency pair |
| `409` | `IDEMPOTENCY_CONFLICT` | Same `requestId` reused with different payload hash or by different owner |
| `409` | `BUDGET_ALREADY_EXISTS` / `CATEGORY_ALREADY_EXISTS` | Duplicate `(user, category, currency, periodType, periodStart)` or `(type, lower(name))` |
| `409` | `PROFILE_VERSION_CONFLICT` / `*_VERSION_CONFLICT` | Stale `@Version` on profile, wallet, transaction, budget, goal, category, or AI apply |
| `409` | `UNDO_WINDOW_EXPIRED` / `DUPLICATE_GROUP_MOVEMENT` | Undo > 7s after delete, or 2nd active `GROUP_MOVEMENT` for same source |
| `422` | `SAVINGS_RESERVE_EXCEEDED` / `INSUFFICIENT_WALLET_BALANCE` | Wallet balance reduced below `reservedBalance` or transfer exceeding `availableBalance` |
| `422` | `OVER_INCOME_CONFIRMATION_REQUIRED` / `INSUFFICIENT_FINANCIAL_DATA` | AI budget apply > `income_baseline` without confirmation, or empty prior month |
| `429` | `AI_RATE_LIMIT_EXCEEDED` | More than `5` AI generate/regenerate calls per user local day |
| `503` | `AI_RATE_LIMIT_UNAVAILABLE` / `AUTH_SERVICE_UNAVAILABLE` | Redis unavailable during AI rate limiting or JWT denylist check (fail-closed) |
