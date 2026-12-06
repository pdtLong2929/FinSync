# Data Model: Personal Finance, Budgeting, Savings, Reporting, System Administration & AI Financial Advisor (Build 3 / PA5)

> *Performed by: Nguyen Le Duc Nhat (24120403) | Reviewed by: Ngo Thai Hoa (24120051) | Edited by: Nguyen Le Duc Nhat (24120403)*

**Source of Truth**: `database_design.md` (Final v1.0, `22` core tables) + `V10` Reference Exchange Rates (`UC-ADM-04 AF-03`)  
**Database Engine**: PostgreSQL 16  
**Flyway Migrations Covered**: `V4` through `V10` *(extending `V1`–`V3` from PA3/PA4 to **23 / 23** tables)*  
**ORM**: Spring Data JPA / Hibernate `7.4.5` (`spring.jpa.hibernate.ddl-auto=validate`)

---

## 1. Complete 23-Table Database Inventory

| Migration | Tables Created / Altered | Count | Domain |
|---|---|---:|---|
| `V1__create_account_tables.sql` *(PA3)* | `users`, `auth_sessions` | 2 | Auth & Account |
| `V2__create_group_expense_tables.sql` *(PA4)* | `categories`, `groups`, `group_members`, `group_invitations`, `group_wallets`, `group_fund_entries`, `group_expenses`, `group_expense_splits`, `settlements` | 9 | Group Expenses & Debt Simplification |
| `V3__seed_default_categories.sql` *(PA4)* | *(Seeds 8 `EXPENSE` + 3 `INCOME` system categories)* | 0 | Seed Data |
| `V4__create_password_reset_tokens.sql` *(M1)* | `password_reset_tokens` | 1 | Password Recovery |
| `V5__create_personal_finance_tables.sql` *(M2)* | `personal_wallets`, `personal_transactions`, `transaction_attachments`, `wallet_transfers` | 4 | Personal Finance & Group Movement |
| `V6__create_budget_and_savings_tables.sql` *(M3)* | `budgets`, `savings_goals`, `savings_contributions` | 3 | Budgets & Savings Goals |
| `V7__create_notifications_table.sql` *(M4)* | `notifications` | 1 | In-App Notifications |
| `V8__create_admin_audit_logs_table.sql` *(M6)* | `admin_audit_logs` | 1 | System Administration |
| `V9__create_ai_analyses_table.sql` *(M7)* | `ai_analyses` (+ `fk_notifications_ai_analysis` on `notifications`) | 1 | AI Financial Advisor |
| `V10__create_exchange_rates_table.sql` *(PA5)* | `exchange_rates` (+ initial `USD -> VND` reference seed) | 1 | Reference Exchange Rates (`UC-ADM-04 AF-03`) |
| **Total** | | **23** | **Complete FinSync v1.0 + PA5 Schema** |

Every table inherits 4 non-null base columns from `BaseEntity` (`@MappedSuperclass`): `id` (`uuid PK`), `created_at` (`timestamptz`), `updated_at` (`timestamptz`), and `version` (`bigint`, `@Version`). All foreign keys enforce `ON DELETE RESTRICT ON UPDATE RESTRICT`.

---

## 2. Entity-Relationship Diagram (`V4`–`V9` Extensions)

```mermaid
erDiagram
    users ||--o{ password_reset_tokens : "user_id"
    users ||--o{ personal_wallets : "user_id"
    personal_wallets ||--o{ personal_transactions : "wallet_id"
    categories o|--o{ personal_transactions : "category_id"
    group_expenses o|--o{ personal_transactions : "group_expense_id"
    settlements o|--o{ personal_transactions : "settlement_id"
    group_fund_entries o|--o{ personal_transactions : "group_fund_entry_id"
    personal_transactions ||--o{ transaction_attachments : "transaction_id"
    personal_wallets ||--o{ wallet_transfers : "from_wallet_id / to_wallet_id"
    users ||--o{ budgets : "user_id"
    categories ||--o{ budgets : "category_id"
    users ||--o{ savings_goals : "user_id"
    savings_goals ||--o{ savings_contributions : "goal_id"
    personal_wallets ||--o{ savings_contributions : "wallet_id"
    users ||--o{ notifications : "user_id"
    budgets o|--o{ notifications : "budget_id"
    group_expenses o|--o{ notifications : "group_expense_id"
    settlements o|--o{ notifications : "settlement_id"
    ai_analyses o|--o{ notifications : "ai_analysis_id"
    users ||--o{ ai_analyses : "user_id"
    users ||--o{ admin_audit_logs : "admin_user_id / target_user_id"
    categories o|--o{ admin_audit_logs : "category_id"
    users o|--o{ exchange_rates : "updated_by_admin_id"
```

---

## 3. Table Specifications (`V4`–`V9`)

### 3.1. `password_reset_tokens` -> `PasswordResetToken` (`V4`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `user_id` | `uuid` | No | `FK -> users(id)` (`fk_password_reset_tokens_user`) |
| `token_hash` | `varchar(64)` | No | `UNIQUE` (`uk_password_reset_tokens_hash`); SHA-256 of raw reset token |
| `expires_at` | `timestamptz` | No | `CHECK (expires_at > created_at)` (`ck_password_reset_tokens_expiry`) |
| `consumed_at` | `timestamptz` | Yes | Populated atomically on reset |
| `revoked_at` | `timestamptz` | Yes | Revoked on subsequent reset or consumption |

Indexes: `idx_password_reset_tokens_user (user_id)`, `idx_password_reset_tokens_expires_at (expires_at)`.

---

### 3.2. `personal_wallets` -> `PersonalWallet` (`V5`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `user_id` | `uuid` | No | `FK -> users(id)` (`fk_personal_wallets_user`) |
| `name` | `varchar(100)` | No | `CHECK (btrim(name) <> '')` |
| `type` | `varchar(20)` | No | `CHECK (type IN ('CASH', 'BANK', 'CREDIT_CARD', 'E_WALLET'))` |
| `currency_code` | `varchar(3)` | No | `CHECK (currency_code IN ('VND', 'USD'))` |
| `opening_balance` | `numeric(19,2)` | No | Default `0`; `CHECK (opening_balance >= 0 OR type = 'CREDIT_CARD')` |
| `color_key` | `varchar(30)` | No | Default `'violet'`; non-blank check |
| `archived_at` | `timestamptz` | Yes | Soft archive timestamp; blocked if `reservedBalance > 0` |

Index: `idx_personal_wallets_user_archived (user_id, archived_at)`. Current balance is derived strictly from the ledger (`opening_balance + INCOME - EXPENSE + transfersIn - transfersOut`), never persisted as a mutable balance column.

---

### 3.3. `personal_transactions` -> `PersonalTransaction` (`V5`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `wallet_id` | `uuid` | No | `FK -> personal_wallets(id)` |
| `category_id` | `uuid` | Yes | `FK -> categories(id)`; required for `PERSONAL`, `NULL` for `GROUP_MOVEMENT` |
| `type` | `varchar(16)` | No | `CHECK (type IN ('INCOME', 'EXPENSE'))` |
| `scope` | `varchar(20)` | No | Default `'PERSONAL'`; `CHECK (scope IN ('PERSONAL', 'GROUP_MOVEMENT'))` |
| `amount` | `numeric(19,2)` | No | `CHECK (amount > 0)` |
| `transaction_date` | `date` | No | User business date |
| `title` | `varchar(200)` | No | Non-blank check |
| `note` | `varchar(2000)` | Yes | Optional user note |
| `group_expense_id` | `uuid` | Yes | `FK -> group_expenses(id)` |
| `settlement_id` | `uuid` | Yes | `FK -> settlements(id)` |
| `group_fund_entry_id` | `uuid` | Yes | `FK -> group_fund_entries(id)` |
| `deleted_at` | `timestamptz` | Yes | Soft-delete timestamp |
| `undo_expires_at` | `timestamptz` | Yes | `deleted_at + 7s`; `CHECK` enforces pair consistency and `undo_expires_at > deleted_at` |
| `request_id` | `uuid` | No | `UNIQUE` (`uk_personal_transactions_request_id`) |
| `request_hash` | `varchar(64)` | No | Canonical SHA-256 payload hash |

Constraints & Indexes: `ck_personal_transactions_scope_links` enforces `PERSONAL` (`category_id NOT NULL` & 3 group FKs `NULL`) vs `GROUP_MOVEMENT` (`category_id NULL` & exactly 1 group FK `NOT NULL`). Indexes: `idx_personal_transactions_wallet_date`, partial `idx_personal_transactions_category_active (category_id, transaction_date) WHERE deleted_at IS NULL`, plus indexes on all 3 group FK columns.

---

### 3.4. `transaction_attachments` -> `TransactionAttachment` (`V5`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `transaction_id` | `uuid` | No | `FK -> personal_transactions(id)` |
| `storage_key` | `varchar(512)` | No | `UNIQUE` (`uk_transaction_attachments_storage_key`), non-blank |
| `original_name` | `varchar(255)` | No | Non-blank |
| `content_type` | `varchar(100)` | No | Non-blank |
| `size_bytes` | `bigint` | No | `CHECK (size_bytes > 0)` |
| `sort_order` | `integer` | No | Default `0`, `CHECK (sort_order >= 0)`, `UNIQUE(transaction_id, sort_order)` |

---

### 3.5. `wallet_transfers` -> `WalletTransfer` (`V5`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `from_wallet_id` | `uuid` | No | `FK -> personal_wallets(id)` |
| `to_wallet_id` | `uuid` | No | `FK -> personal_wallets(id)`; `CHECK (from_wallet_id <> to_wallet_id)` |
| `amount` | `numeric(19,2)` | No | `CHECK (amount > 0)` |
| `transfer_date` | `date` | No | Business transfer date |
| `note` | `varchar(2000)` | Yes | Optional note |
| `request_id` | `uuid` | No | `UNIQUE` (`uk_wallet_transfers_request_id`) |
| `request_hash` | `varchar(64)` | No | Canonical SHA-256 payload hash |

Indexes: `idx_wallet_transfers_from_date`, `idx_wallet_transfers_to_date`.

---

### 3.6. `budgets` -> `Budget` (`V6`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `user_id` | `uuid` | No | `FK -> users(id)` |
| `category_id` | `uuid` | No | `FK -> categories(id)` (service validates `EXPENSE`) |
| `title` | `varchar(150)` | No | Non-blank |
| `currency_code` | `varchar(3)` | No | `VND` or `USD` |
| `period_type` | `varchar(16)` | No | `CHECK (period_type IN ('WEEKLY', 'MONTHLY'))` |
| `period_start` | `date` | No | Inclusive start (`Mon` for `WEEKLY`, `1st` for `MONTHLY`) |
| `period_end` | `date` | No | Inclusive end; `CHECK (period_end >= period_start)` |
| `limit_amount` | `numeric(19,2)` | No | `CHECK (limit_amount > 0)` |
| `archived_at` | `timestamptz` | Yes | Soft archive timestamp |

Unique & Indexes: `uk_budgets_user_cat_cur_period (user_id, category_id, currency_code, period_type, period_start)`, `idx_budgets_user_period`, `idx_budgets_category`.

---

### 3.7. `savings_goals` -> `SavingsGoal` & `savings_contributions` -> `SavingsContribution` (`V6`)

- **`savings_goals`**: `user_id` (`FK`), `name` (`varchar(150)`), `currency_code` (`VND`|`USD`), `target_amount > 0`, `start_date`, `target_date` (`NULL` or `>= start_date`), `note`, `archived_at` (blocked if `savedAmount > 0`). Index: `idx_savings_goals_user_archived`.
- **`savings_contributions`**: `goal_id` (`FK`), `wallet_id` (`FK`), `type` (`ALLOCATE` | `RELEASE`), `amount > 0`, `entry_date`, `note`, `request_id` (`UNIQUE` `uk_savings_contributions_request_id`), `request_hash`. Indexes: `idx_savings_contributions_goal_date`, `idx_savings_contributions_wallet_date`.

---

### 3.8. `notifications` -> `Notification` (`V7` + `V9` FK)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `user_id` | `uuid` | No | `FK -> users(id)` |
| `type` | `varchar(24)` | No | `BUDGET_80`, `BUDGET_100`, `DEBT_REMINDER`, `SETTLEMENT_RECORDED`, `AI_READY`, `SYSTEM` |
| `title` | `varchar(200)` | No | Non-blank |
| `body` | `varchar(2000)` | No | Non-blank; never stores tokens or secrets |
| `budget_id` | `uuid` | Yes | `FK -> budgets(id)`; non-null iff `BUDGET_80` / `BUDGET_100` |
| `group_expense_id` | `uuid` | Yes | `FK -> group_expenses(id)`; non-null iff `DEBT_REMINDER` |
| `settlement_id` | `uuid` | Yes | `FK -> settlements(id)`; non-null iff `SETTLEMENT_RECORDED` |
| `ai_analysis_id` | `uuid` | Yes | `FK -> ai_analyses(id)` added in `V9`; non-null iff `AI_READY` |
| `dedup_key` | `varchar(200)` | No | Non-blank; `UNIQUE(user_id, dedup_key)` (`uk_notifications_user_dedup`) |
| `read_at` | `timestamptz` | Yes | Populated when marked read |

Indexes: `idx_notifications_user_created (user_id, created_at DESC)`, partial `idx_notifications_user_unread (user_id, created_at) WHERE read_at IS NULL`.

---

### 3.9. `admin_audit_logs` -> `AdminAuditLog` (`V8`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `admin_user_id` | `uuid` | No | `FK -> users(id)` (actor with `ROLE_ADMIN`) |
| `target_user_id` | `uuid` | Yes | `FK -> users(id)`; non-null iff `USER_LOCK` / `USER_UNLOCK` |
| `category_id` | `uuid` | Yes | `FK -> categories(id)`; non-null iff `CATEGORY_*` |
| `action` | `varchar(24)` | No | `USER_LOCK`, `USER_UNLOCK`, `CATEGORY_CREATE`, `CATEGORY_UPDATE`, `CATEGORY_ARCHIVE`, `CATEGORY_RESTORE` |
| `reason` | `varchar(500)` | Yes | Required non-blank for `USER_LOCK` (`ck_admin_audit_logs_lock_reason`) |
| `before_data` | `jsonb` | Yes | `NULL` on `CATEGORY_CREATE`; otherwise JSON object |
| `after_data` | `jsonb` | No | JSON object (`jsonb_typeof(after_data) = 'object'`) |

Indexes: `idx_admin_audit_logs_admin_created`, `idx_admin_audit_logs_target_user_created`, `idx_admin_audit_logs_category_created`.

---

### 3.10. `ai_analyses` -> `AiAnalysis` (`V9` — Table `22 / 22`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `user_id` | `uuid` | No | `FK -> users(id)` |
| `analysis_month` | `date` | No | 1st day of planning month (`EXTRACT(DAY FROM analysis_month) = 1`); `UNIQUE(user_id, analysis_month)` (`uk_ai_analyses_user_month`) |
| `currency_code` | `varchar(3)` | No | Locked on initial creation (`VND` or `USD`) |
| `source` | `varchar(16)` | No | `CHECK (source IN ('AI', 'BASIC'))` |
| `generation_number` | `integer` | No | Default `1`, `> 0` |
| `schema_version` | `integer` | No | Default `1`, `>= 1` |
| `limited_history` | `boolean` | No | `CHECK (limited_history = (baseline_month_count < 3))` |
| `baseline_month_count` | `smallint` | No | `CHECK (baseline_month_count BETWEEN 0 AND 3)` |
| `generated_at` | `timestamptz` | No | Timestamp of latest generation |
| `input_snapshot` | `jsonb` | No | JSON object (`period`, `baseline`, `categories[]`, `goals[]`) |
| `result` | `jsonb` | No | JSON object (`summary`, `anomalies[]`, `budget_suggestions[]`, `savings_reserve`, `goal_assessments[]`) |
| `application_history` | `jsonb` | No | Default `'[]'::jsonb`; JSON array of `{request_id, request_hash, applied_at, generation_number, actor_user_id, currency_code, over_income_confirmed, changes[]}` |

Index: `idx_ai_analyses_user_month_desc (user_id, analysis_month DESC)`.

---

### 3.11. `exchange_rates` -> `ExchangeRate` (`V10` — Table `23 / 23`)

| Column | PostgreSQL | Null | Constraints / Notes |
|---|---|---|---|
| `base_currency` | `varchar(3)` | No | `CHECK (base_currency IN ('VND', 'USD'))` |
| `target_currency` | `varchar(3)` | No | `CHECK (target_currency IN ('VND', 'USD'))`; `CHECK (base_currency <> target_currency)` |
| `rate` | `numeric(19,6)` | No | `CHECK (rate > 0)` |
| `source` | `varchar(100)` | No | Default `'ADMIN_MANUAL'`; non-blank check |
| `effective_at` | `timestamptz` | No | Default `CURRENT_TIMESTAMP` |
| `updated_by_admin_id` | `uuid` | Yes | `FK -> users(id)` (`fk_exchange_rates_admin`); `NULL` only for `SYSTEM_DEFAULT` seed |
| `note` | `varchar(500)` | Yes | Optional admin note |

Indexes: `idx_exchange_rates_pair_effective (base_currency, target_currency, effective_at DESC, created_at DESC)`, `idx_exchange_rates_admin (updated_by_admin_id)`. Initial seed: `'33333333-3333-4333-8333-333333333301'` (`USD -> VND`, `25000.000000`, `SYSTEM_DEFAULT`). Append-only reference history; never alters historical ledger balances or debts.

---

## 4. Redis Keyspace (Outside PostgreSQL 23 Tables)

| Key Pattern | TTL | Purpose & Failure Semantics |
|---|---|---|
| `auth:deny:access:{jti}` | Remaining access token lifetime + clock skew (`<= 60s`) | Immediate access JWT revocation on logout/lock. Redis unavailable -> fail-closed `503 AUTH_SERVICE_UNAVAILABLE`. |
| `ai:rate:{userId}:{yyyy-MM-dd}` | `86400s` (24 hours, set on `INCR == 1` via Lua) | Atomic per-user daily AI analysis limit (`finsync.ai.daily-limit`, default `5`). Redis unavailable -> fail-closed `503 AI_RATE_LIMIT_UNAVAILABLE`. |
