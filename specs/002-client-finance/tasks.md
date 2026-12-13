---

description: "Dependency-ordered implementation tasks for FinSync Client Finance"
---

# Tasks: FinSync Client Finance

**Input**: Design documents from `specs/002-client-finance/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/`

**Tests**: Test tasks are included because the plan defines automated validation and each story specifies an independent test.

**Organization**: Tasks are grouped by user story so each increment can be implemented and validated independently after the foundational phase.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel with other marked tasks because it edits separate files and has no incomplete-task dependency.
- **[Story]**: User-story traceability label; setup, foundational, and polish tasks are unlabelled.
- Every task names the source or test file path it creates or changes.

## Path Conventions

- Android: `src/mobile/android/app/src/main/java/com/finsync/mobile/` and `src/mobile/android/app/src/{test,androidTest}/java/com/finsync/mobile/`
- Backend: `src/backend/src/main/java/com/finsync/` and `src/backend/src/test/java/com/finsync/`
- AI service: `src/ai-service/app/` and `src/ai-service/tests/`
- Infrastructure: `src/backend/src/main/resources/`, `.github/workflows/`, and `deploy/postgres/`

## Phase 1: Setup

**Purpose**: Scaffold the three planned projects and pin compatible build and test toolchains.

- [x] T001 [P] Scaffold the Android application and module structure in `src/mobile/android/settings.gradle.kts`, `src/mobile/android/build.gradle.kts`, and `src/mobile/android/app/build.gradle.kts` using Kotlin, Jetpack Compose, Coroutines, and Retrofit.
- [x] T002 [P] Scaffold the Spring Boot 3 / Java 21 backend Maven project in `src/backend/pom.xml` with Spring Security, Spring Data JPA, Flyway, and SpringDoc dependencies.
- [x] T003 [P] Scaffold the Python 3.10+ FastAPI project and application entry point in `src/ai-service/pyproject.toml` and `src/ai-service/app/main.py`.
- [x] T004 [P] Pin compatible Android unit, Compose UI, and instrumentation test dependencies in `src/mobile/android/app/build.gradle.kts`.
- [x] T005 [P] Configure backend unit, MVC/API, and PostgreSQL integration test dependencies and profiles in `src/backend/pom.xml`.
- [x] T006 [P] Configure pytest and FastAPI test dependencies in `src/ai-service/pyproject.toml`.

**Checkpoint**: The three projects build independently and their required test runners are available.

## Phase 2: Foundational

**Purpose**: Establish the authoritative schema, authenticated ownership, shared financial invariants, client architecture, and CI gates required by all stories.

**Critical**: Complete this phase before implementing any user story.

- [x] T007 Create the versioned Flyway migration in `src/backend/src/main/resources/db/migration/V1__database_design_v1.sql` matching all 22 tables and constraints in `database_design.md` v1.0; use `numeric(19,2)`, restrictive foreign keys, and no duplicated balance columns or new business tables.
- [x] T008 Configure JPA schema validation and PostgreSQL 16/Flyway settings in `src/backend/src/main/resources/application.yml`, including `ddl-auto=validate` and the account-time-zone/UTC date-time boundaries.
- [x] T009 Derive ownership from the verified authentication principal in `src/backend/src/main/java/com/finsync/security/CurrentUser.java` and `src/backend/src/main/java/com/finsync/security/ResourceAuthorization.java`; the minimum email/password registration and JWT sign-in flow is implemented in the auth package.
- [x] T010 Implement shared exact-money, currency-precision, account-time-zone, API-error, and optimistic-version primitives in `src/backend/src/main/java/com/finsync/finance/domain/Money.java`, `src/backend/src/main/java/com/finsync/finance/domain/BusinessDate.java`, and `src/backend/src/main/java/com/finsync/finance/dto/ApiExceptionHandler.java`; preserve the design rules "Keep VND and USD totals separate" and "Validate currency precision before database numeric coercion."
- [x] T011 Implement transactional request-ID and canonical-payload-hash handling in `src/backend/src/main/java/com/finsync/finance/service/IdempotencyService.java`; matching retries return the original result, while reuse with different content returns a conflict.
- [x] T012 Scaffold Android dependency injection, navigation, screen-scoped ViewModels, and common UI state in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/navigation/AppNavigation.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/components/UiState.kt`.
- [x] T013 Implement the Retrofit client, authenticated request integration, serialization, and shared load/save error mapping in `src/mobile/android/app/src/main/java/com/finsync/mobile/data/remote/FinSyncApi.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/data/remote/ApiClient.kt`; do not add a durable offline ledger or database.
- [x] T014 Configure build, automated test, OpenAPI validation, and container-build jobs in `.github/workflows/ci.yml`; keep all credentials environment-provided and out of tracked files.
- [x] T015 Define PostgreSQL durable-commit and recovery expectations for confirmed financial writes in `deploy/postgres/README.md`, with no success response before commit and a recovery procedure that satisfies SC-011.

**Checkpoint**: Database v1.0, authenticated access, exact money/date rules, retries, client foundation, and CI are ready.

## Phase 3: User Story 1 - Review financial position and manage wallets (Priority: P1)

**Goal**: Show authoritative per-currency financial overview and allow the user to create, edit, archive, and restore personal wallets.

**Independent Test**: With a user who has wallets and transactions in multiple currencies, verify overview and wallet details, create/edit/archive/restore a wallet, and reconcile balances without combining currencies.

### Tests for User Story 1

- [X] T016 [P] [US1] Add backend API tests for per-user overview, wallet validation, archived-wallet inclusion, and balance projections in `src/backend/src/test/java/com/finsync/finance/controller/WalletControllerTest.java`.
- [X] T017 [P] [US1] Add Android Compose UI tests for overview, wallet CRUD, privacy hiding, empty states, and multi-currency display in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/overview/OverviewWalletFlowTest.kt`.

### Implementation for User Story 1

- [X] T018 [P] [US1] Map wallet and ledger read models to the v1.0 tables in `src/backend/src/main/java/com/finsync/finance/entity/PersonalWalletEntity.java` and `src/backend/src/main/java/com/finsync/finance/repository/WalletRepository.java`; enforce "Negative balances are preserved; opening balance is nonnegative except credit-card accounts."
- [X] T019 [US1] Implement authorized wallet create/read/update/archive/restore and per-currency overview aggregation in `src/backend/src/main/java/com/finsync/finance/service/WalletService.java`; derive balance from the ledger and keep archived wallets in net worth.
- [X] T020 [US1] Expose overview and wallet operations from the contract in `src/backend/src/main/java/com/finsync/finance/controller/OverviewController.java` and `src/backend/src/main/java/com/finsync/finance/controller/WalletController.java`.
- [X] T021 [P] [US1] Implement overview and wallet DTOs, repositories, and domain mappings in `src/mobile/android/app/src/main/java/com/finsync/mobile/data/repository/WalletRepository.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/domain/model/Wallet.kt`.
- [X] T022 [US1] Implement overview charts, per-currency totals, wallet list/details, and honest loading/empty/error states in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/overview/OverviewScreen.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/wallets/WalletListScreen.kt`.
- [X] T023 [US1] Implement wallet create/edit/archive/restore forms and amount-privacy reveal behavior in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/wallets/WalletEditorScreen.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/overview/AmountPrivacyState.kt`.

**Checkpoint**: Overview and wallet operations work independently and reconcile against ledger-derived balances.

## Phase 4: User Story 2 - Record and manage personal transactions (Priority: P1)

**Goal**: Record income and expenses, search retained history, edit personal transactions, undo soft deletion, and attach private receipts.

**Independent Test**: Record income and expense entries, reconcile wallet balances and history, then search/filter, edit, delete/undo, and attach a receipt without duplicate writes.

### Tests for User Story 2

- [X] T024 [P] [US2] Add backend API and PostgreSQL integration tests for transaction validation, filtering, cursor ordering, edit concurrency, seven-second undo, and receipt ownership in `src/backend/src/test/java/com/finsync/finance/controller/TransactionControllerTest.java`.
- [X] T025 [P] [US2] Add Android UI tests for transaction entry, combined filters, retained drafts, receipt upload errors, and undo expiry in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/transactions/TransactionFlowTest.kt`.

### Implementation for User Story 2

- [X] T026 [P] [US2] Map personal transactions, category references, and receipt references to v1.0 in `src/backend/src/main/java/com/finsync/finance/entity/PersonalTransactionEntity.java` and `src/backend/src/main/java/com/finsync/finance/entity/TransactionAttachmentEntity.java`; enforce "System-managed; income/expense type must match use; archived categories remain readable on history but cannot be selected for new activity." and "Amount is positive; VND has no fraction and USD has at most two decimal places. `PERSONAL` requires a category and no group source. `GROUP_MOVEMENT` has exactly one source and no category."
- [X] T027 [US2] Implement transaction create/read/edit, server-side filters, and bounded keyset pagination in `src/backend/src/main/java/com/finsync/finance/service/TransactionService.java` and `src/backend/src/main/java/com/finsync/finance/repository/TransactionRepository.java`, ordered by `(transaction_date DESC, id DESC)` with no product-level record-count cap.
- [X] T028 [US2] Implement confirmed soft deletion and same-identity restore within seven seconds in `src/backend/src/main/java/com/finsync/finance/service/TransactionUndoService.java`; reject expired undo and preserve receipt references during the undo window.
- [X] T029 [US2] Implement private receipt upload and authorized short-lived access in `src/backend/src/main/java/com/finsync/finance/service/TransactionAttachmentService.java`; recheck transaction ownership on every access and keep file bytes outside PostgreSQL.
- [X] T030 [US2] Expose transaction CRUD, filters, pagination, undo, and attachment operations from the OpenAPI contract in `src/backend/src/main/java/com/finsync/finance/controller/TransactionController.java`.
- [X] T031 [P] [US2] Implement transaction DTOs, repository paging, and request-ID reuse for same-payload retries in `src/mobile/android/app/src/main/java/com/finsync/mobile/data/repository/TransactionRepository.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/domain/model/Transaction.kt`.
- [X] T032 [US2] Implement transaction entry, detail/edit, searchable filterable history, and explicit authorized group-movement source selection with source-derived values and matching-wallet currency in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/transactions/TransactionEditorScreen.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/transactions/TransactionHistoryScreen.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/transactions/TransactionDetailScreen.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/transactions/TransactionViewModel.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/auth/AuthViewModel.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/MainActivity.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/data/repository/GroupRepository.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/data/repository/TransactionRepository.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/domain/model/Transaction.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/data/remote/FinanceApiModels.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/data/remote/FinSyncApi.kt`, and tests in `src/mobile/android/app/src/test/java/com/finsync/mobile/data/repository/GroupMovementSourceTest.kt` and `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/transactions/TransactionFlowTest.kt`.

**Checkpoint**: Personal transaction and receipt operations preserve identity, ownership, and exactly-once financial effects.

## Phase 5: User Story 3 - Transfer money between personal wallets (Priority: P1)

**Goal**: Preview and confirm atomic, same-currency transfers between eligible wallets without changing income, spending, or net worth.

**Independent Test**: Transfer between two same-owner wallets, reconcile both balances and reports, and verify invalid inputs, cancellation, and retry do not create partial or duplicate effects.

### Tests for User Story 3

- [X] T033 [P] [US3] Add PostgreSQL integration tests for transfer ownership, currency, active-wallet, sufficient-funds, atomicity, and idempotent retry rules in `src/backend/src/test/java/com/finsync/finance/service/TransferServiceTest.java`.
- [X] T034 [P] [US3] Add Compose tests for transfer preview, confirmation, cancellation, stale review, and server errors in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/wallets/TransferFlowTest.kt`.

### Implementation for User Story 3

- [X] T035 [US3] Map append-only transfers and implement locked source/destination validation and atomic debit/credit in `src/backend/src/main/java/com/finsync/finance/entity/WalletTransferEntity.java` and `src/backend/src/main/java/com/finsync/finance/service/TransferService.java`; enforce "Same owner and currency; both wallets active; source has sufficient available funds; debit/credit are atomic. Append-only and excluded from income/spending."
- [X] T036 [US3] Expose transfer preview and confirmed transfer operations from the API contract in `src/backend/src/main/java/com/finsync/finance/controller/TransferController.java`; exclude transfers from income and expense totals.
- [X] T037 [US3] Implement transfer preview/review/confirmation and retry reconciliation in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/wallets/TransferScreen.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/data/repository/TransferRepository.kt`.

**Checkpoint**: Transfer sides commit exactly once and never appear as income or spending.

## Phase 6: User Story 4 - Review budgets and financial reports (Priority: P1)

**Goal**: Create and monitor budgets, receive deduplicated threshold notifications, and explore reports and matching drill-down transactions.

**Independent Test**: Reconcile weekly/monthly budgets and reports against personal expenses, including threshold crossings, group exclusions, empty states, and invalid filters.

### Tests for User Story 4

- [X] T038 [P] [US4] Add backend integration tests for timezone period boundaries, budget uniqueness, personal-scope filtering, threshold deduplication, and report drill-down consistency in `src/backend/src/test/java/com/finsync/finance/service/BudgetReportServiceTest.java`.
- [X] T039 [P] [US4] Add Android UI tests for budget status/editing, report filters, chart drill-down, empty states, and invalid-range retention in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/budgets/BudgetReportFlowTest.kt`.

### Implementation for User Story 4

- [X] T040 [US4] Implement budget persistence and period validation in `src/backend/src/main/java/com/finsync/finance/entity/BudgetEntity.java` and `src/backend/src/main/java/com/finsync/finance/service/BudgetService.java`; enforce "Unique by owner/category/currency/period type/start. Weekly period is Monday-Sunday; monthly period is calendar month in the account time zone. Spent amount is derived from undeleted personal expenses only."
- [X] T041 [US4] Implement budget status, category/wallet/period reports, comparison baselines, and matching drill-down queries in `src/backend/src/main/java/com/finsync/finance/service/ReportService.java` and `src/backend/src/main/java/com/finsync/finance/repository/ReportRepository.java`; leave growth undefined when the comparison baseline is zero.
- [X] T042 [US4] Implement budget and report endpoints from the API contract in `src/backend/src/main/java/com/finsync/finance/controller/BudgetController.java` and `src/backend/src/main/java/com/finsync/finance/controller/ReportController.java`.
- [X] T043 [US4] Implement budget status/editor and report compare/category/trend screens in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/budgets/BudgetScreen.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/reports/ReportScreen.kt`; show over-budget percentages above 100% without capping.

**Checkpoint**: Budget and report totals use the same undeleted personal-transaction set and account-time-zone calendar boundaries.

## Phase 7: User Story 5 - Create and access expense groups (Priority: P1)

**Goal**: Create and view groups, manage members and invitations by role, and accept only valid scoped invitations.

**Independent Test**: Create a group and owner, inspect member permissions, then exercise invitation acceptance, expiry/revocation, unauthorized access, and empty states.

### Tests for User Story 5

- [X] T044 [P] [US5] Add backend integration tests for atomic group/owner/fund creation, stable member identity, invitation scope/expiry, membership authorization, and archive rules in `src/backend/src/test/java/com/finsync/groups/service/GroupServiceTest.java`.
- [X] T045 [P] [US5] Add Android UI tests for group creation/list/details, role-gated controls, invitation join, and invalid invitation states in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/groups/GroupAccessFlowTest.kt`.

### Implementation for User Story 5

- [X] T046 [US5] Map groups, members, invitations, and shared wallets to v1.0 in `src/backend/src/main/java/com/finsync/groups/entity/GroupEntity.java`, `src/backend/src/main/java/com/finsync/groups/entity/GroupMemberEntity.java`, and `src/backend/src/main/java/com/finsync/groups/entity/GroupInvitationEntity.java`; enforce "Exactly one active Owner; names are not identity proof. Guests have no account access." and "Currency is VND or USD and cannot change after financial activity. Archived groups are read-only."
- [X] T047 [US5] Implement atomic group/Owner/shared-wallet creation, membership, invitations, role authorization, archive/restore, and leave/remove constraints in `src/backend/src/main/java/com/finsync/groups/service/GroupService.java` and `src/backend/src/main/java/com/finsync/groups/service/InvitationService.java`; preserve "One shared-fund ledger per group; currency inherits from group. Balance is derived from fund entries; it is not a bank account." Use hashed invitation tokens and never log raw tokens.
- [X] T048 [US5] Expose authorized group, member, invitation, and invitation-acceptance operations in `src/backend/src/main/java/com/finsync/groups/controller/GroupController.java` and `src/backend/src/main/java/com/finsync/groups/controller/InvitationController.java`.
- [X] T049 [US5] Implement group list/create/overview, member management, and scoped invitation flows in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/groups/GroupListScreen.kt`, `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/groups/GroupDetailsScreen.kt`, and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/groups/InvitationScreen.kt`.

**Checkpoint**: Group access is membership-scoped; only the Owner can manage roles, invitations, and the shared fund.

## Phase 8: User Story 6 - Record and split group expenses (Priority: P1)

**Goal**: Preview and record immutable group expenses with exact, equal, percentage, or shares-based allocation and one valid funding source.

**Independent Test**: Record expenses using all supported split modes and both funding sources; verify exact allocation conservation, permissions, and rejection without partial ledger writes.

### Tests for User Story 6

- [X] T050 [P] [US6] Add PostgreSQL transaction tests for split conservation/remainders, membership, funding source, currency, fund balance, idempotency, and atomic expense/splits/fund debit in `src/backend/src/test/java/com/finsync/groups/service/GroupExpenseServiceTest.java`.
- [X] T051 [P] [US6] Add Compose tests for each split mode, ordered remainder preview, Owner-only fund selection, retained invalid drafts, and confirmation in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/groups/GroupExpenseFlowTest.kt`.

### Implementation for User Story 6

- [X] T052 [US6] Implement expense and split mappings and deterministic currency-unit allocation in `src/backend/src/main/java/com/finsync/groups/entity/GroupExpenseEntity.java`, `src/backend/src/main/java/com/finsync/groups/entity/GroupExpenseSplitEntity.java`, and `src/backend/src/main/java/com/finsync/groups/service/ExpenseSplitCalculator.java`; enforce "At least one cost-bearing member; allocations sum exactly to expense in smallest currency units. Equal-split remainder uses stable order."
- [X] T053 [US6] Implement preview and atomic confirmed group-expense writes in `src/backend/src/main/java/com/finsync/groups/service/GroupExpenseService.java`; enforce "Exactly one source: one member pays all or group fund. Group currency only. Recorded expenses are append-only and cannot create a personal expense automatically." Require Owner authorization for fund use.
- [X] T054 [US6] Expose preview and create operations from the contract in `src/backend/src/main/java/com/finsync/groups/controller/GroupExpenseController.java`; enforce exact amounts, percentages from 0 to 100 with at most two decimal places, and integer shares from 1 to 1,000,000.
- [X] T055 [US6] Implement group expense entry and review UI for payer/fund, split mode, per-member allocations, and total confirmation in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/groups/GroupExpenseEditorScreen.kt`.

**Checkpoint**: Each accepted expense, its allocations, and any fund debit commit together or not at all.

## Phase 9: User Story 7 - Review group balances, fund entries, and settle debts (Priority: P1)

**Goal**: Derive group debts, record externally completed partial/full settlements, and maintain auditable shared-fund entries.

**Independent Test**: Reconcile net balances from expenses and splits, record an external partial settlement or fund entry, and verify correct remaining debt with no personal-spending side effect.

### Tests for User Story 7

- [X] T056 [P] [US7] Add backend integration tests for debt simplification, settlement debt limits, fund contributions/refunds, Owner permissions, and idempotent writes in `src/backend/src/test/java/com/finsync/groups/service/GroupBalanceSettlementTest.java`.
- [X] T057 [P] [US7] Add Android UI tests for debt direction, settlement review/cancel, partial settlement, and shared-fund history in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/groups/GroupBalanceSettlementFlowTest.kt`.

### Implementation for User Story 7

- [X] T058 [US7] Implement ledger-derived net balances and debt-preserving settlement suggestions in `src/backend/src/main/java/com/finsync/groups/service/GroupBalanceService.java`; derive amounts from expenses, splits, and settlements rather than storing a second balance.
- [X] T059 [US7] Implement append-only externally confirmed settlements and fund contributions/refunds in `src/backend/src/main/java/com/finsync/groups/entity/SettlementEntity.java`, `src/backend/src/main/java/com/finsync/groups/entity/GroupFundEntryEntity.java`, and `src/backend/src/main/java/com/finsync/groups/service/SettlementService.java`; enforce "Recorded only after external payment; amount cannot exceed current debt; partial payment is allowed. Append-only and does not create personal income/expense automatically." and "Contributions/refunds identify a member; expense entries link one group expense. Fund cannot be overdrawn. Expense and fund debit commit atomically."
- [X] T060 [US7] Expose balance, settlement, and fund-entry operations in `src/backend/src/main/java/com/finsync/groups/controller/GroupBalanceController.java` and `src/backend/src/main/java/com/finsync/groups/controller/SettlementController.java`.
- [X] T061 [US7] Implement group balance, settlement confirmation, and fund history screens in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/groups/GroupBalancesScreen.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/groups/SettlementScreen.kt`; clearly state that payments occur outside FinSync.

**Checkpoint**: Debt and fund history reconcile from append-only records, and external payments never create personal income or expenses.

## Phase 10: User Story 8 - Set and track savings goals (Priority: P2)

**Goal**: Create goals, allocate/release funds between same-owner/same-currency wallets, and prevent spending reserved funds.

**Independent Test**: Create a goal, allocate and release money, verify progress without wallet expense entries, and reject allocation/release/spending that exceeds available or reserved funds.

### Tests for User Story 8

- [X] T062 [P] [US8] Add backend integration tests for goal ownership/currency, allocation reservations, release limits, append-only history, and archive rules in `src/backend/src/test/java/com/finsync/finance/service/SavingsGoalServiceTest.java`.
- [X] T063 [P] [US8] Add Android UI tests for goal creation/progress, allocation/release, incompatible currencies, and reserved-funds validation in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/goals/SavingsGoalFlowTest.kt`.

### Implementation for User Story 8

- [X] T064 [P] [US8] Map goals and allocation/release ledger rows in `src/backend/src/main/java/com/finsync/finance/entity/SavingsGoalEntity.java` and `src/backend/src/main/java/com/finsync/finance/entity/SavingsContributionEntity.java`; enforce "Goal owner/currency are stable once it has contributions" and "Archive is allowed only with zero allocated amount."
- [X] T065 [US8] Implement locked allocate/release operations and wallet available-balance reservation checks in `src/backend/src/main/java/com/finsync/finance/service/SavingsGoalService.java`; enforce same owner/currency, append-only entries, and progress as allocations minus releases without creating expenses.
- [X] T066 [US8] Expose goal read/create/update/archive and allocation/release operations in `src/backend/src/main/java/com/finsync/finance/controller/SavingsGoalController.java`.
- [X] T067 [US8] Implement goal progress, allocation/release review, and reserved-funds validation UI in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/goals/SavingsGoalsScreen.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/goals/GoalAllocationScreen.kt`.

**Checkpoint**: Goal progress reconciles to allocation history, and wallet actions cannot spend reserved amounts.

## Phase 11: User Story 9 - Receive and act on financial advice (Priority: P2)

**Goal**: Generate monthly or on-demand single-currency analysis, show labeled advice and fallback results, and apply selected suggestions only after confirmation.

**Independent Test**: Generate analysis from eligible prior-month data, verify privacy filtering and limited-history labels, confirm a selected suggestion, and verify history, rate limits, and fallback behavior.

### Tests for User Story 9

- [X] T068 [P] [US9] Add FastAPI tests for internal authentication, request validation, privacy-safe aggregate input, provider failure, and response validation in `src/ai-service/tests/test_analysis_api.py`.
- [X] T069 [P] [US9] Add backend integration tests for account-time-zone scheduling/rate limits, monthly uniqueness, no-data handling, privacy filtering, fallback, and confirmed suggestion history in `src/backend/src/test/java/com/finsync/analysis/service/AnalysisServiceTest.java`.
- [X] T070 [P] [US9] Add Android UI tests for source/period labels, limited history, basic-analysis/error states, and explicit suggestion confirmation in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/analysis/AnalysisFlowTest.kt`.

### Implementation for User Story 9

- [X] T071 [P] [US9] Implement the private FastAPI analysis endpoint and validated input/output models in `src/ai-service/app/main.py` and `src/ai-service/app/schemas.py`; authenticate service calls with environment-provided credentials and do not log payloads or credentials.
- [X] T072 [US9] Implement account-time-zone monthly scheduling, eligible-data aggregation, single-currency baselines, privacy filtering, and validated persistence in `src/backend/src/main/java/com/finsync/analysis/service/AnalysisService.java` and `src/backend/src/main/java/com/finsync/analysis/service/AnalysisScheduler.java`; enforce "Unique per user/planned month. Persist only validated successful results; retain confirmed applications."
- [X] T073 [US9] Implement the private AI-service client and labeled BASIC fallback in `src/backend/src/main/java/com/finsync/analysis/client/AiServiceClient.java` and `src/backend/src/main/java/com/finsync/analysis/service/AnalysisFallbackService.java`; exclude direct identity, user-entered names, notes, and receipt images from provider payloads.
- [X] T074 [US9] Implement analysis history/current/generate and confirmed selected-suggestion application endpoints in `src/backend/src/main/java/com/finsync/analysis/controller/AnalysisController.java` and `src/backend/src/main/java/com/finsync/analysis/service/SuggestionApplicationService.java`; recheck data version and require separate confirmation when proposed totals exceed baseline income.
- [X] T075 [US9] Implement analysis, anomaly, recommendation, history, and confirmation screens in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/analysis/AnalysisScreen.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/analysis/SuggestionReviewScreen.kt`.

**Checkpoint**: Analysis is private, labeled, non-authoritative until confirmation, and retains the last valid result on provider failure.

## Phase 12: Polish & Cross-Cutting Concerns

**Purpose**: Complete notifications, accessibility/performance validation, contract consistency, and financial data recovery requirements across stories.

- [X] T076 [P] Implement authorized in-app notification persistence, deduplication, inbox/read endpoints, and deep-link reauthorization in `src/backend/src/main/java/com/finsync/finance/entity/NotificationEntity.java`, `src/backend/src/main/java/com/finsync/finance/service/NotificationService.java`, and `src/backend/src/main/java/com/finsync/finance/controller/NotificationController.java`; enforce "Unique per user/event key; recipients and deep links are authorized again on access."
- [X] T077 [P] Implement the notification inbox and authorized current-state deep-link handling in `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/notifications/NotificationInboxScreen.kt` and `src/mobile/android/app/src/main/java/com/finsync/mobile/ui/notifications/NotificationRepository.kt`.
- [ ] T078 Validate all primary Android flows for WCAG 2.2 AA, TalkBack, Switch Access, text scaling, and contrast in `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/accessibility/PrimaryFlowsAccessibilityTest.kt` and record any manual checks in `specs/002-client-finance/quickstart.md`.
- [ ] T079 Measure SC-009 end-to-end response timing and tune overview/list queries and financial saves without changing ledger semantics in `src/backend/src/test/java/com/finsync/finance/performance/ClientFinancePerformanceTest.java` and `src/mobile/android/app/src/androidTest/java/com/finsync/mobile/performance/ClientFinanceLatencyTest.kt`.
- [X] T080 Verify the SpringDoc output against `specs/002-client-finance/contracts/client-finance.openapi.yaml` and the internal FastAPI schema against `specs/002-client-finance/contracts/ai-service.openapi.yaml`; update contract annotations and generated schemas in `src/backend/src/main/java/com/finsync/` and `src/ai-service/app/` together.
- [ ] T081 Validate durable PostgreSQL storage, backup/restore, and recovery of confirmed financial commits against SC-011 in `deploy/postgres/README.md`; confirm the API acknowledges a write only after commit.
- [ ] T082 Run every build, automated test, container build, API smoke test, and end-to-end scenario in `specs/002-client-finance/quickstart.md`; resolve failures without changing the v1.0 schema or weakening acceptance criteria.

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: T001-T003 can start immediately in parallel; T004-T006 depend on their corresponding project scaffold.
- **Foundational (Phase 2)**: Depends on Setup. T007-T015 block all user stories.
- **User Stories (Phases 3-11)**: Depend on the foundational phase. The stories are independently implementable after it; implement in priority order when working serially.
- **Polish (Phase 12)**: Depends on the stories being integrated; notification inbox depends on the shared authenticated API and notification service contracts.

### User Story Dependencies

- **US1 (P1)**: No dependency on another story after the foundation.
- **US2 (P1)**: Depends on the shared wallet model/readiness from US1; transaction-specific backend and client work can proceed alongside the remaining US1 UI work.
- **US3 (P1)**: Depends on wallets from US1 and uses personal-ledger balance semantics from US2.
- **US4 (P1)**: Uses personal transaction/category data from US2.
- **US5 (P1)**: No dependency on another story after the foundation.
- **US6 (P1)**: Depends on group and membership authorization from US5.
- **US7 (P1)**: Depends on group expense/split data from US6.
- **US8 (P2)**: Uses wallets from US1 and transaction/transfer balance invariants from US2/US3.
- **US9 (P2)**: Uses personal, group, budget, goal, and notification data from US2/US4/US6/US7/US8.

### Within Each User Story

- Story test tasks precede implementation tasks.
- Entity/repository mappings precede services; services precede controllers and client integration.
- Financial confirmation uses the current server version and request identity; stale data requires a new review.
- Complete the independent test criteria listed for each story before moving to dependent stories.

### Parallel Opportunities

- T001-T003 can be scaffolded concurrently; T004-T006 can proceed concurrently after their respective project scaffold.
- Backend API tests and Android UI tests for a story edit different files and can be authored in parallel.
- After the foundation, US1 and US5 can start in parallel. US2 follows wallet model readiness; US3 follows US1/US2 wallet-balance semantics; US4 follows US2; US6 follows US5; US7 follows US6; US8 follows US1/US2/US3; and US9 follows the data-producing stories.
- Within a story, independent client tests and backend tests are parallel; backend service and Android repository/UI tasks can proceed in parallel when their shared API contract is stable.
- Polish accessibility, performance, contract validation, and recovery work can proceed in parallel after feature integration.

## Parallel Example: User Story 1

```text
Task: T016 backend overview/wallet API tests in src/backend/src/test/java/com/finsync/finance/controller/WalletControllerTest.java
Task: T017 Android overview/wallet UI tests in src/mobile/android/app/src/androidTest/java/com/finsync/mobile/ui/overview/OverviewWalletFlowTest.kt
Task: T018 wallet mapping in src/backend/src/main/java/com/finsync/finance/entity/PersonalWalletEntity.java
Task: T021 Android wallet repository and model in src/mobile/android/app/src/main/java/com/finsync/mobile/data/repository/WalletRepository.kt
```

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Setup and Foundational phases.
2. Complete US1 for overview and wallet management.
3. **Stop and validate US1 independently** before expanding scope.
4. Add US2 and US3 as the next personal-ledger increments.

### Incremental Delivery

1. Deliver US1 as the MVP.
2. Add US2-US3 for personal transactions and transfers.
3. Add US4 budgets and reports.
4. Add US5-US7 group access, shared expenses, balances, and settlements in dependency order.
5. Add US8 savings goals and US9 financial analysis, then complete cross-cutting validation.

### Parallel Team Strategy

1. Complete Setup and Foundational tasks together.
2. Assign US1 and US5 to separate implementers; start US2 when the shared wallet model is ready.
3. Start US3/US4 after their personal-ledger prerequisites and US6/US7 in group dependency order.
4. Implement US8 and US9 after their source data is available; integrate Polish tasks once stories are merged.

## Notes

- `[P]` marks only tasks that can work in separate files without waiting on incomplete tasks.
- Preserve database design v1.0: no duplicated balances, offline outbox, currency conversion, or unsupported business tables.
- Authenticated user and member identity must come from the server-side principal and group relationships, not client-supplied owner IDs or display names.
- Financial writes are append-only where specified, atomic, version-checked, idempotent, and acknowledged only after commit.

## Phase 13: Convergence

- [x] T083 [US2] Implement authorized group-source linkage and atomic `GROUP_MOVEMENT` persistence for eligible group expenses, settlements, and fund entries; add a versioned Flyway migration, update the API/OpenAPI contract, and test ownership, membership, source, currency, idempotency, and personal-report exclusion in `src/backend/src/main/java/com/finsync/finance/entity/PersonalTransactionEntity.java`, `src/backend/src/main/java/com/finsync/finance/service/TransactionService.java`, `src/backend/src/main/java/com/finsync/finance/controller/TransactionController.java`, `src/backend/src/main/resources/db/migration/`, `src/backend/src/test/java/com/finsync/finance/controller/TransactionControllerTest.java`, and `specs/002-client-finance/contracts/client-finance.openapi.yaml` per FR-009 and US2/AC7 (missing).
- [ ] T084 Configure and rehearse a PostgreSQL recovery strategy that preserves every acknowledged commit, using synchronous replication or equivalent zero-RPO durability; document deployment settings and recovery evidence in `deploy/postgres/` per SC-011 (missing; blocked until a deployment provider and failure domain are selected).
