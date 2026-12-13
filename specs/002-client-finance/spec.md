# Feature Specification: FinSync Client Finance

**Feature Branch**: `[002-client-finance]`

**Created**: 2026-11-09

**Status**: Draft

**Input**: User description: "Create a specification for the client functionality based on the client and Data & Logic use cases, UC-CLI-01–12 prototypes, and README.md; ensure compatibility with database_design.md."

## Clarifications

### Session 2026-11-09

- Q: Which timezone should determine transaction dates, weekly/monthly budget boundaries, and the start of a new month for automatic analysis? → A: The timezone configured for the account (`users.time_zone`).
- Q: What response-time target should apply to core reads and financial saves, measured at the 95th percentile? → A: At most 2 seconds for reads and 3 seconds for saves.
- Q: How much personal transaction history must each account be able to access without deleting older records? → A: No fixed product limit; retain history and use pagination and filters.
- Q: What minimum accessibility target should apply to the client's primary flows in v1.0? → A: WCAG 2.2 AA.
- Q: After a server or storage failure, what maximum data loss is acceptable for confirmed financial transactions? → A: No confirmed transactions may be lost.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Review financial position and manage wallets (Priority: P1)

The user reviews their financial overview, wallet balances, recent income and expenses, and budget status, and can create, edit, archive, or restore personal wallets.

**Why this priority**: This is the primary entry point for understanding financial position and managing personal ledgers.

**Independent Test**: With an account containing wallets and sample transactions, inspect the overview and wallet details, create/edit/archive/restore a wallet, and reconcile displayed balances with the ledger.

**Acceptance Scenarios**:

1. **Given** the user has wallets and transactions in multiple currencies, **When** they open Overview, **Then** net worth is shown separately for each currency and VND is not added to USD.
2. **Given** the user is viewing the overview, **When** they select a period or data point, **Then** income, spending, and the chart reflect that selection; if data is absent, the app shows an honest zero or empty state.
3. **Given** a wallet has a balance and history, **When** the user archives and then restores it, **Then** the wallet and its history remain intact; an archived wallet cannot receive new transactions but remains included in net worth.
4. **Given** a non-credit-card wallet has a negative balance, **When** the user opens its list or details, **Then** the negative sign is preserved; a credit card may show a negative debt balance.
5. **Given** the user enables amount privacy on the overview, **When** they view the screen, **Then** amounts remain hidden until explicitly revealed; the setting does not change financial records.
6. **Given** the user enters an empty wallet name or invalid wallet details, **When** they save, **Then** the app identifies what needs correction and does not create or change the wallet.

### User Story 2 - Record and manage personal transactions (Priority: P1)

The user records income or expenses in a wallet, searches and filters history, views and edits personal transactions, or soft-deletes and restores a transaction within the allowed period.

**Why this priority**: Transactions are the primary source for wallet balances, budgets, reports, and analysis.

**Independent Test**: Record one income and one expense; verify balances, history, and reports; then filter, edit, delete, and undo without creating duplicates.

**Acceptance Scenarios**:

1. **Given** the user has an active wallet and a category of the matching type, **When** they save a valid income or expense, **Then** it appears once in history and updates the wallet balance correctly.
2. **Given** a transaction uses a particular currency, **When** the user enters a fractional VND amount, more than two USD decimal places, a zero/negative amount, or an out-of-range value, **Then** the app rejects the save and retains the entered data for correction.
3. **Given** the user searches transaction history, **When** they combine text, transaction type, wallet, category, date range, or amount range, **Then** only entries matching all selected criteria appear; they can clear filters to return to the original list.
4. **Given** no transactions match, **When** results are shown, **Then** the app displays a no-results state with a way to clear filters and does not show fabricated data.
5. **Given** the user edits an active personal transaction, **When** they save valid changes, **Then** the transaction retains its identity, affected balances and summaries are recalculated, and an older edit cannot overwrite newer changes.
6. **Given** the user requests deletion of a personal transaction, **When** they confirm, **Then** it is excluded from current summaries and can be restored for 7 seconds; undo restores the same transaction once, and an expired undo is not reported as successful.
7. **Given** the user wants to record a group-related event in a personal wallet, **When** they explicitly select an authorized group source, **Then** the wallet entry is recorded as a group movement, excluded from personal spending/budgets/reports, and is not created automatically when the group event is saved.
8. **Given** a transaction has a receipt image, **When** the user attaches or opens a valid image, **Then** it is linked to the transaction and visible only to its owner; an upload failure does not create another transaction.

### User Story 3 - Transfer money between personal wallets (Priority: P1)

The user transfers money between two eligible personal wallets and reviews the transfer before recording it.

**Why this priority**: An internal transfer must change wallet balances without distorting income, spending, or net worth.

**Independent Test**: Transfer money between two wallets owned by the same user and in the same currency; reconcile both balances, net worth, reports, and transfer history; verify cancellation and invalid inputs.

**Acceptance Scenarios**:

1. **Given** two active wallets belong to the same user and share a currency, **When** the user reviews and confirms a valid transfer, **Then** the source decreases and destination increases by the same amount, with no income or expense recorded.
2. **Given** the source and destination are the same, belong to different users, use different currencies, or are archived, **When** the user confirms, **Then** the app rejects the transfer without changing either wallet.
3. **Given** the transfer exceeds the source wallet's available balance, **When** the user confirms, **Then** the app reports insufficient funds and records no partial transfer.
4. **Given** the user edits or cancels at the review step, **When** they have not confirmed, **Then** no transfer or balance change is recorded.
5. **Given** a transfer request is resent because its outcome is uncertain, **When** the user retries the same action, **Then** the app reconciles the result without recording a second debit or credit.

### User Story 4 - Review budgets and financial reports (Priority: P1)

The user monitors personal budgets, drills down to contributing expenses, and views reports by period, category, or trend.

**Why this priority**: Budgets and reports help users identify overspending and understand financial changes.

**Independent Test**: Prepare personal income/expenses, weekly/monthly budgets, and a group expense; reconcile budget status, reports, charts, and drill-down transactions.

**Acceptance Scenarios**:

1. **Given** a personal budget and personal expenses in its period, **When** the user opens budget status, **Then** the app shows the limit, spent, remaining, and percentage from the same transaction set; the percentage may exceed 100%.
2. **Given** a weekly or monthly budget, **When** its period is displayed, **Then** a week runs Monday through Sunday and a month runs from its first through last day; group transactions and group movements in personal wallets are excluded from budget spending.
3. **Given** spending crosses 80% or 100% of a budget, **When** a threshold is crossed for the first time in that period, **Then** the user receives one corresponding notification, with no duplicate notification for that threshold in the same period.
4. **Given** the user selects Compare, Category, or Trend and filters by period, wallet, or category, **When** valid filters are applied, **Then** the chart, totals, and drill-down list use the same set of active personal transactions.
5. **Given** there is no data or the previous comparison period totals zero, **When** the user views a report, **Then** the app shows an empty state or an undefined comparison rate rather than inventing growth.
6. **Given** the start date is after the end date or the amount range is invalid, **When** the user applies filters, **Then** the app explains the error and retains the last valid result.
7. **Given** the user creates or updates a budget, **When** the category is an active expense category and the period and limit are valid, **Then** the budget is saved for the correct owner, currency, period type, and start date without duplicating the same scope.
8. **Given** there is no budget for a category and period, **When** the user opens Budgets, **Then** the app shows that no budget is set and does not assume a limit or create one automatically.

### User Story 5 - Create and access expense groups (Priority: P1)

The user creates a group, views existing groups and members, or joins with a valid invitation.

**Why this priority**: Groups are the basis for recording shared expenses, calculating member obligations, and managing shared funds.

**Independent Test**: Create a group with an owner and members, open its overview, verify permissions, and test valid/invalid invitations and the empty state.

**Acceptance Scenarios**:

1. **Given** the signed-in user enters a valid group name, **When** they create the group, **Then** it has exactly one active Owner—the creator—a shared wallet with an initial balance of zero, and appears in the group list.
2. **Given** the group has no financial activity, **When** the creator selects VND or USD, **Then** the group is created in that currency; its currency cannot change after financial activity begins.
3. **Given** the group has account-holding members and guests without accounts, **When** the Owner adds members, **Then** each member has a stable identity; a display name is not used to authenticate a user.
4. **Given** the Owner creates a valid invitation, **When** its recipient signs in and accepts, **Then** the invitation links only the intended account or guest within its scope; an expired, revoked, or invalid invitation adds no member.
5. **Given** a regular member opens a group, **When** they view members, transactions, and balances, **Then** they can access only groups they belong to; only the Owner can manage roles, invitations, and the shared fund.
6. **Given** a group is archived or a member leaves, **When** the group is opened, **Then** its history remains readable; an archived group accepts no new activity, and a member with a nonzero net debt cannot leave.
7. **Given** a group name or invitation is invalid, **When** the user saves or joins, **Then** the app explains the error and creates no phantom group or membership.

### User Story 6 - Record and split group expenses (Priority: P1)

An authorized member records a group expense, selects a member payer or the shared fund, allocates the cost among members, and reviews the split before recording it.

**Why this priority**: Accurate expense splitting is essential to group balances and debts.

**Independent Test**: Record an expense using each supported split mode; verify that split totals match the expense and that member/fund balances change exactly once.

**Acceptance Scenarios**:

1. **Given** an active group member selects at least one cost-bearing member and a valid funding source, **When** they enter a positive expense with an expense category and valid date, **Then** the review shows the payer/fund, split mode, each allocation, and a total equal to the expense before confirmation.
2. **Given** the user selects an equal split, **When** the amount cannot be divided evenly into the smallest currency unit, **Then** the remainder is distributed deterministically according to the selected member order and the allocations still total the expense.
3. **Given** the user selects exact amounts, percentages, or shares, **When** they confirm, **Then** exact amounts total the expense, each percentage is between 0 and 100 with at most two decimal places and percentages total 100%, and each share is an integer from 1 to 1,000,000; the result is shown before saving.
4. **Given** a member pays for the expense, **When** it is saved, **Then** exactly one member fronts the full amount and each member's debt reflects their share and the amount fronted by the payer.
5. **Given** the shared fund pays for the expense, **When** the Owner confirms the save, **Then** the fund decreases by the expense amount, regular members cannot use this funding option, and no member is also recorded as payer.
6. **Given** a member, percentage, split total, amount, fund balance, or permission is invalid, **When** the expense is saved, **Then** the whole expense is rejected, the draft is retained for correction, and no partial ledger entry is made.
7. **Given** a group expense has been recorded, **When** the user views it, **Then** the expense and its splits cannot be edited or deleted in this version, and no personal expense is automatically created for the payer.
8. **Given** an expense uses a currency different from the group's currency, **When** the user enters it, **Then** the current version rejects conversion or recording; no unrecorded exchange rate is applied.

### User Story 7 - Review group balances, fund entries, and settle debts (Priority: P1)

Members review who owes whom and group history; after settling externally, they record a partial or full debt payment or an eligible fund entry.

**Why this priority**: Users need transparent debts while FinSync must not hold or transfer funds.

**Independent Test**: Record an expense shared by several members, reconcile net balances, record an externally completed settlement, and verify the remaining debt without changing personal spending.

**Acceptance Scenarios**:

1. **Given** group expenses, splits, and recorded settlements exist, **When** a member opens Group Balances, **Then** the app calculates net balances from those entries, labels the direction of each debt correctly, and any simplified settlement suggestions preserve every member's net position.
2. **Given** two members have an outstanding debt, **When** the payer confirms that payment was made externally and records a valid settlement, **Then** the settlement is recorded as confirmed and the debt decreases by that amount, with no personal income or expense created automatically.
3. **Given** a settlement is less than the outstanding debt, **When** it is recorded, **Then** the remaining debt stays visible; an amount exceeding the current debt is rejected and the member is asked to review the balance.
4. **Given** the user is reviewing a settlement, **When** they cancel, **Then** debt and history remain unchanged.
5. **Given** an active member is the payer, receiver, or Owner, **When** they record an externally completed payment, **Then** the receiver does not need to approve it in this version; other members cannot record the settlement.
6. **Given** a member has actually contributed money to the shared fund, **When** the contribution is recorded after the external payment, **Then** the fund increases once and the entry is not counted as personal spending.
7. **Given** the Owner refunds money from the shared fund, **When** the positive amount does not exceed the fund balance and the recipient is a valid member, **Then** one refund entry is recorded; an amount exceeding the balance is rejected.
8. **Given** a settlement, fund entry, or create request is resent after a network error, **When** the user retries the same content, **Then** the app returns the recorded outcome instead of applying the financial action twice.

### User Story 8 - Set and track savings goals (Priority: P2)

The user creates savings goals, allocates money from a wallet to a goal, releases allocated money, and tracks progress.

**Why this priority**: README identifies savings as a client feature, and the data design includes goals and allocation history.

**Independent Test**: Create a goal, allocate funds from a compatible wallet, inspect progress, release part of the allocation, and attempt to exceed available funds.

**Acceptance Scenarios**:

1. **Given** a valid goal name, currency, and target amount, **When** the user creates the goal, **Then** it appears with zero progress.
2. **Given** a goal and wallet have the same owner and currency and are active, **When** the user allocates no more than the wallet's unallocated balance, **Then** goal progress increases without recording a wallet expense.
3. **Given** money is allocated to a goal/wallet pair, **When** the user releases some or all of it, **Then** progress decreases accordingly and the user cannot release more than is allocated.
4. **Given** spending, a transfer, or a balance change would leave a wallet balance below its allocated funds, **When** the user confirms the action, **Then** it is rejected until enough funds are released.
5. **Given** a goal has no allocated funds, **When** the user archives it, **Then** it accepts no new allocations and retains its history; a goal with allocated funds cannot be archived.

### User Story 9 - Receive and act on financial advice (Priority: P2)

The user views monthly financial analysis, identifies anomalies, reviews budget and savings suggestions, applies selected suggestions after confirmation, and views analysis history.

**Why this priority**: AI is a key differentiator, but advice must be transparent and must not change ledgers or budgets without user consent.

**Independent Test**: Provide prior-month and baseline data, request an analysis, verify data labels and recommendations, apply a partial budget suggestion after confirmation, and view the result history.

**Acceptance Scenarios**:

1. **Given** the user has personal income/expense data or their share of group spending for the previous month, **When** they open or request analysis, **Then** the app shows results in one currency, compares up to three baseline months, and labels limited history when fewer months are available.
2. **Given** there is no eligible income or expense data in the previous month, **When** the user requests analysis, **Then** the app explains that there is not enough data and does not create a fabricated result.
3. **Given** an AI or basic analysis exists, **When** the user views anomalies, budget suggestions, or goal progress, **Then** each finding shows its currency, data period, source, and excluded data; a category is flagged if it exceeds its budget or is more than 30% above its baseline average; currencies are not mixed.
4. **Given** the user chooses only some budget suggestions, **When** they select categories and limits, **Then** only selected changes are applied; the total suggested budgets and savings reserve cannot exceed baseline income without a separate warning and confirmation.
5. **Given** the user has not confirmed an AI suggestion, **When** they view it, **Then** wallets, transactions, budgets, and goals remain unchanged.
6. **Given** the advice service fails, returns invalid output, or times out, **When** an AI result cannot be created, **Then** the app provides a labeled basic analysis if enough data exists or an actionable error otherwise; an existing result remains available.
7. **Given** the user requests regeneration in the same month, **When** they reopen history, **Then** there is only one current result for that month, confirmed applications remain in history, and no more than five user-requested analyses are accepted per day.
8. **Given** data is prepared for analysis, **When** it is shared externally, **Then** user identity, names of people/groups/goals, transaction notes, and receipt images are excluded; only necessary aggregated figures are shared.

### Edge Cases

- If the user has no wallets, transactions, budgets, groups, or eligible AI data, show a contextual empty state without fabricated figures.
- Wallet balances may be negative because of personal transactions; transfers and savings allocations must still respect available balance.
- Archived categories remain visible on historical transactions but cannot be selected for new transactions or budgets.
- Multiple currencies are displayed and analyzed separately; this version does not convert currency or combine net worth across currencies.
- If data changes between review and confirmation, require a refresh and new review; do not silently overwrite newer data.
- On a network or save failure, do not report success without an acknowledged result; retain a valid draft for retry.
- Retrying the same financial request must not create duplicate ledger entries; reuse of the same request identity with different content is rejected.
- Only the account owner can access personal wallets, transactions, receipts, budgets, goals, and analysis; group members can access only authorized group data.
- Archived groups are read-only; former members may read history but cannot add new activity.
- An expense cannot be split without at least one cost-bearing member; the payer does not have to be one of the members bearing the cost.
- A group expense is funded either by one member or by the group fund, never both.
- A zero, already-settled, or changed debt cannot be used to record a new settlement without reviewing the current balance.
- Soft-deleted personal transactions retain receipt references for undo; an expired undo does not recreate a transaction.
- If the comparison period is zero, no growth percentage is shown; budget progress is not capped at 100%.
- Concurrent actions must not exceed the shared-fund balance, allocated savings, or outstanding debt.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The app MUST let an active user view their overview, wallets, transactions, budgets, goals, reports, groups, notifications, and analysis.
- **FR-002**: The app MUST display net worth separately for each currency, including archived wallets; it MUST NOT convert or add VND and USD.
- **FR-003**: The user MUST be able to create, view, update, archive, and restore cash, bank, credit-card, and e-wallet accounts; opening balances for non-credit-card wallets MUST be nonnegative, and referenced wallets MUST NOT be deleted with their history.
- **FR-004**: A wallet balance MUST reflect its opening balance, undeleted personal-ledger transactions of both scopes, and incoming/outgoing transfers; transfers MUST NOT count as income or spending in reports.
- **FR-005**: The user MUST be able to record positive income or expenses in an active wallet with a system category of the matching type and a transaction date; users MUST NOT create custom categories in v1.0, and amounts MUST follow VND/USD precision rules.
- **FR-006**: The app MUST support transaction search/filtering across retained history without a fixed per-user transaction-count cap, paginate transaction history, and allow the user to view and edit active personal transactions.
- **FR-007**: Deleting a personal transaction MUST require confirmation, exclude it from current summaries, and allow undo for 7 seconds; undo MUST restore the same transaction without duplication.
- **FR-008**: The app MUST allow users to attach receipt images to transactions; image access MUST follow transaction ownership.
- **FR-009**: A group-related personal-wallet entry MUST be created only by explicit user choice, link to the correct authorized source, and be excluded from personal spending, budgets, and reports.
- **FR-010**: A wallet transfer MUST be recorded only between active wallets owned by the same user and using the same currency; the amount MUST NOT exceed available source balance.
- **FR-011**: A transfer MUST be reviewed and confirmed before recording, update both wallet balances atomically, and leave net worth in that currency and income/spending unchanged.
- **FR-012**: The user MUST be able to view, create, and update weekly/monthly budgets by expense category, currency, and period without creating duplicate scope.
- **FR-013**: A weekly budget MUST run Monday through Sunday, and a monthly budget from the first through last day of the month in the account's configured timezone (`users.time_zone`); spent amounts MUST include only undeleted personal expenses in the period.
- **FR-014**: A budget MUST show its limit, amount spent, amount remaining, and percentage; the percentage may exceed 100%, and details and drill-down MUST use the same transaction set.
- **FR-015**: The app MUST create a single notification when each 80% or 100% budget threshold is crossed in a period; crossing both thresholds at once may create both notifications.
- **FR-016**: Personal reports MUST summarize by period, report type, category, and wallet; only undeleted personal transactions count as personal income/spending.
- **FR-017**: Reports MUST show an empty state when data is absent and leave the growth rate undefined when the comparison baseline is zero.
- **FR-018**: The app MUST allow a group to be created with one active Owner and one shared fund; group currency MUST be VND or USD and cannot change after financial activity begins.
- **FR-019**: Each group member MUST have a distinct identity; a guest may have only a display name and no account access, and a name MUST NOT serve as identity proof.
- **FR-020**: Only the Owner MUST manage invitations, membership, roles, and fund refunds; expired, revoked, or out-of-scope invitations MUST NOT grant membership.
- **FR-021**: Active members MUST be able to view data for groups they belong to; archived groups and former members MUST NOT create new activity.
- **FR-022**: Group expenses MUST support equal, exact-amount, percentage (0–100 with at most two decimal places), and shares (integer from 1 to 1,000,000) splits; allocations MUST total the expense.
- **FR-023**: Expense splitting MUST conserve the smallest currency unit and distribute remainders in a stable order; the user MUST review allocations before confirmation.
- **FR-024**: Each group expense MUST have exactly one funding source: one member paying the full amount or the group fund; spending from the group fund MUST require the Owner and MUST NOT automatically create a personal expense.
- **FR-025**: An expense, its allocations, and any related fund debit MUST be recorded atomically; invalid members, categories, funding, allocation totals, or fund balance MUST reject the entire operation.
- **FR-026**: A recorded group expense, settlement, transfer, fund entry, or savings allocation/release MUST NOT be directly edited or deleted in v1.0.
- **FR-027**: Group debt MUST be derived from recorded expenses, splits, and settlements; any debt-simplification proposal MUST preserve each member's net balance.
- **FR-028**: A settlement MUST be recorded only after the user confirms that payment occurred outside the app; partial settlement is allowed but MUST NOT exceed current debt.
- **FR-029**: A fund contribution MUST be recorded only after money was actually transferred externally; the Owner may record a positive refund no greater than the fund balance.
- **FR-030**: A savings goal MUST belong to one user and one currency; allocations and releases MUST use a wallet with the same owner and currency.
- **FR-031**: Goal progress MUST equal currently allocated funds; allocation MUST NOT reduce the wallet ledger balance, release MUST NOT exceed the allocation, and wallet activity MUST NOT reduce the balance below the amount allocated.
- **FR-032**: The app MUST show goal progress and retain its history; a goal may be archived only when it has no allocated funds.
- **FR-033**: Financial analysis MUST support on-demand requests and automatic monthly generation at the start of a new month in the account's configured timezone (`users.time_zone`); analysis MUST use one currency, the previous month, and up to three baseline months, label limited history, flag categories over budget or more than 30% above baseline average, and produce no result without eligible data.
- **FR-034**: Data shared for analysis MUST contain only necessary aggregates; user identity, notes, user-entered names, and receipt images MUST NOT be shared.
- **FR-035**: Analysis MUST show its source and data period; suggestions MUST NOT change wallets, transactions, budgets, or goals before explicit user confirmation.
- **FR-036**: The user MUST be able to apply selected budget suggestions after review; application MUST check the current data version and require separate confirmation if the total exceeds baseline income.
- **FR-037**: If AI analysis fails or returns invalid output, the app MUST show a labeled basic analysis when enough data exists; otherwise it MUST provide an error/retry path and preserve any existing result.
- **FR-038**: Each user MUST have at most one current result per planned month; confirmed applications MUST remain in history, and no more than five user-requested analyses may be accepted per account-timezone calendar day.
- **FR-039**: The app MUST show budget, group, debt-reminder, and analysis notifications only to authorized recipients; opening a notification link MUST recheck access and current state.
- **FR-040**: Load/save failures MUST be surfaced; the app MUST NOT report success before data is recorded, and retrying an operation MUST NOT duplicate its financial effect.

### Key Entities *(include if feature involves data)*

- **User**: An active account that owns private financial data and may participate in groups.
- **Personal Wallet**: A ledger with a name, type, currency, opening balance, and archive state; its current balance is derived from ledger entries.
- **Category**: A system-managed income or expense category; archived categories remain referenced by historical records.
- **Personal Transaction**: An income, expense, or explicitly linked group movement with a date, amount, applicable category, wallet, note, and deletion state.
- **Transaction Attachment**: A receipt-image reference associated with a transaction; it does not change the transaction amount.
- **Wallet Transfer**: A transfer between two wallets of the same user and currency; it is not income or spending.
- **Budget**: A personal limit scoped to a category, currency, period type, and period dates.
- **Group and Member**: A group with a currency and one active Owner, plus account-holding members or guests; invitations have a scope and expiry.
- **Group Wallet and Fund Entry**: A ledger for contributions, refunds, and expenses of a shared fund; it is not a bank account.
- **Group Expense and Split**: A shared cost funded by one member or the group fund, with member allocations and a split method.
- **Settlement**: A debt payment completed outside the app and recorded in the group ledger.
- **Savings Goal and Allocation**: A user's target and the history of money allocated from or released to a wallet.
- **Notification**: An event shown to a user and optionally linked to a budget, group, settlement, or analysis.
- **Financial Analysis**: A result scoped to a user, planned month, and currency, including input aggregates, advice, source label, and application history.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: At least 90% of new users can open the overview and record their first valid transaction within 3 minutes without assistance.
- **SC-002**: 100% of confirmed transactions, transfers, group expenses, splits, settlements, and fund entries are reflected exactly once in relevant summaries.
- **SC-003**: 100% of accepted group expenses have allocations that sum exactly to the expense, including amounts that cannot be split evenly.
- **SC-004**: 100% of displayed report and budget results match their selected transaction set; group transactions are not duplicated as personal spending.
- **SC-005**: At least 95% of test users can complete one primary task—recording a transaction, transferring money, splitting an expense, or viewing debts—on their first attempt.
- **SC-006**: 100% of invalid, unauthorized, over-debt, over-fund, or currency-incompatible requests are rejected without partial financial changes.
- **SC-007**: Users can distinguish empty data, errors, basic analysis, limited history, and unrecorded requests; none is presented as a false success.
- **SC-008**: 100% of AI suggestions remain unapplied to budgets or goals until the user explicitly confirms them.
- **SC-009**: At least 95% of overview and list read operations MUST show a result within 2 seconds, and at least 95% of financial save operations MUST show a confirmed result within 3 seconds, measured from the user's action to the client displaying the server response.
- **SC-010**: All screens used by the primary client flows MUST conform to WCAG 2.2 AA.
- **SC-011**: Confirmed financial transactions MUST be recoverable without data loss after a server or storage failure.

## Assumptions

- This specification covers the regular-user client for users with a valid active session; registration, sign-in, password recovery, and the administration portal are specified separately.
- `database_design.md` v1.0 Final is authoritative where Data & Logic use cases conflict with the current data model. UC-CLI prototypes are simulated Figma Make screens; they illustrate UI states but do not prove backend persistence or native Android behavior.
- FinSync is a manual bookkeeping tool: it does not collect bank credentials, hold funds, or execute real transfers or payments.
- Only VND and USD are supported in this version. They are never added together or converted.
- Personal budgets/reports include PERSONAL-scope transactions; GROUP_MOVEMENT entries affect wallet balances only. Group consumption is counted through expense splits and is not automatically written to personal wallets.
- Each group expense has one payer or one shared-fund source. Multiple payers, mixed funding, and editing/deleting recorded group expenses are unsupported.
- A settlement is recorded only after external payment; v1 has no recipient-approval state. Contributions represent money already transferred, and the Owner records fund refunds within the balance. The pending confirmation/rejection/withdrawal flows for contributions and settlements, group-expense refunds, and recipient-confirmed fund returns in UC-DL-05/07/08 are out of scope because the current data design cannot represent those states.
- Durable offline financial synchronization, conflict resolution, versioned automatic monthly reports, and report export are deferred; the client must not promise successful offline synchronization or export until the data model supports them.
- UC-CLI-08 prototypes cover viewing budget status only. Budget creation/update is included from README, UC-DL-09, and the data design, and requires separate prototype and acceptance validation.
- Savings-goal management appears in README and the data design but has no corresponding UC-CLI prototype; these scenarios require separate design and validation.
- AI is advisory and does not post ledger entries. Analysis uses one currency, aggregates only, and the applicable monthly history; AI behavior is also described in `uc-ai-features.md`.
- Receipt images are attached explicitly by users; a file failure must not create a false ledger entry or change its amount.
- The Success Criteria targets are proposed acceptance thresholds for testing, not measured prototype results.

### Database v1.0 Compatibility

- Business dates are entered by users; date defaults and calendar-period boundaries MUST use the account's configured timezone (`users.time_zone`). Creation and update timestamps use UTC, and the backend validates the configured timezone.
- Personal financial data belongs to the user identified by the active session; group access requires active membership in that group. Guests cannot sign in.
- Wallet balance equals opening balance plus income minus expenses on undeleted personal transactions, plus incoming transfers minus outgoing transfers. Net worth includes archived wallets and preserves negative balances.
- Personal reports, budgets, and personal AI spending include only PERSONAL-scope transactions. v1 budgets include personal spending only; group spending may be included in analysis through the user's split share.
- Amounts must be positive; VND has no fractional units and USD supports at most two decimal places. Amounts in reports, wallets, and groups are never combined across currencies.
- A wallet's currency cannot change once referenced by a transaction, transfer, or savings allocation. Income/expense categories must match the transaction type; archived categories cannot be used for new activity.
- Financial history is retained. Only personal transactions support soft deletion and a 7-second undo. Transfers, group activity, settlements, fund entries, and savings allocations are append-only.
- A group expense, its splits, and any related fund debit must all succeed or all fail. Split totals must equal the expense; a fund debit must match it; the group and all members involved must belong to the same group.
- A GROUP_MOVEMENT must link to the correct source, user, type, and currency and cannot be duplicated for the same user/source, even across that user's wallets.
- Financial actions must recheck available funds, debt, allocated savings, and the latest data version before recording. If values changed since review, the user must review again.

### Traceability and Evidence

| Client capability | Use-case source | Prototype evidence |
|---|---|---|
| Overview | [UC-CLI-01](../../PA/PA3/use-cases/uc-cli-01-view-financial-overview.md) | [UC-CLI-01](../../PA/PA3/screenshots/prototypes/UC-CLI-01/UC-CLI-01_BF_01_Overview.png) |
| Personal wallets | [UC-CLI-02](../../PA/PA3/use-cases/uc-cli-02-manage-personal-wallets.md) | [UC-CLI-02](../../PA/PA3/screenshots/prototypes/UC-CLI-02/UC-CLI-02_BF_01_CreateWallet.png) |
| Wallet transfers | [UC-CLI-03](../../PA/PA3/use-cases/uc-cli-03-transfer-funds-between-wallets.md) | [UC-CLI-03](../../PA/PA3/screenshots/prototypes/UC-CLI-03/UC-CLI-03_BF_01_TransferReview.png) |
| Record income/expenses | [UC-CLI-04](../../PA/PA3/use-cases/uc-cli-04-record-income-or-expense.md) | [UC-CLI-04](../../PA/PA3/screenshots/prototypes/UC-CLI-04/UC-CLI-04_BF_02_ValidExpenseForm.png) |
| Search transactions | [UC-CLI-05](../../PA/PA3/use-cases/uc-cli-05-search-and-filter-transactions.md) | [UC-CLI-05](../../PA/PA3/screenshots/prototypes/UC-CLI-05/UC-CLI-05_BF_01_SearchHistory.png) |
| View/edit transactions | [UC-CLI-06](../../PA/PA3/use-cases/uc-cli-06-view-and-edit-transaction.md) | [UC-CLI-06](../../PA/PA3/screenshots/prototypes/UC-CLI-06/UC-CLI-06_BF_01_EditedTransaction.png) |
| Delete/undo transactions | [UC-CLI-07](../../PA/PA3/use-cases/uc-cli-07-delete-and-restore-transaction.md) | [UC-CLI-07](../../PA/PA3/screenshots/prototypes/UC-CLI-07/UC-CLI-07_BF_02_DeletedTransaction.png) |
| Budgets | [UC-CLI-08](../../PA/PA3/use-cases/uc-cli-08-view-budget-status.md) | [UC-CLI-08](../../PA/PA3/screenshots/prototypes/UC-CLI-08/UC-CLI-08_BF_01_BudgetStatus.png) |
| Reports | [UC-CLI-09](../../PA/PA3/use-cases/uc-cli-09-view-and-filter-financial-reports.md) | [UC-CLI-09](../../PA/PA3/screenshots/prototypes/UC-CLI-09/UC-CLI-09_BF_01_CompareReport.png) |
| Groups and members | [UC-CLI-10](../../PA/PA3/use-cases/uc-cli-10-create-join-and-view-groups.md) | [UC-CLI-10](../../PA/PA3/screenshots/prototypes/UC-CLI-10/UC-CLI-10_BF_01_CreatedGroup.png) |
| Group expenses and splits | [UC-CLI-11](../../PA/PA3/use-cases/uc-cli-11-add-and-split-group-expense.md), [UC-DL-06](../../PA/PA3/use-cases/data-logic-use-cases.md) | [UC-CLI-11](../../PA/PA3/screenshots/prototypes/UC-CLI-11/UC-CLI-11_BF_01_EqualSplitReview.png) |
| Debts and settlements | [UC-CLI-12](../../PA/PA3/use-cases/uc-cli-12-view-and-settle-group-debts.md), [UC-DL-07](../../PA/PA3/use-cases/data-logic-use-cases.md) | [UC-CLI-12](../../PA/PA3/screenshots/prototypes/UC-CLI-12/UC-CLI-12_BF_01_DebtSummary.png) |
| Savings goals | [README](../../README.md), [UC-DL-10 notes](../../PA/PA3/use-cases/data-logic-backend-notes.md) | No UC-CLI prototype available |
| AI Advisor | [README](../../README.md), [AI use cases](../../PA/PA3/use-cases/uc-ai-features.md) | [UC-AI-01](../../PA/PA3/screenshots/prototypes/UC-AI-01/S03.png) |

Client prototypes are simulated UI evidence and do not verify APIs, database persistence, real authentication, or native Android behavior. Expanded workflows without prototype evidence are identified above and require separate validation.
