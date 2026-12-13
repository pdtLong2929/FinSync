# Data Model: FinSync Client Finance

**Authority**: `database_design.md` v1.0 Final remains authoritative for existing ledger invariants. The implementation uses additive migrations for category metadata and receipt references; it does not duplicate derived balances.

## Scope and Ownership

All personal records are scoped to the authenticated `users.id`. Group records are accessible only to active group members; guests are ledger participants, not authenticated principals. The client never supplies an owner ID as authorization evidence. The backend loads and authorizes referenced rows before returning or mutating them.

Account, category, authentication-session, and admin-audit entities are platform foundations. This feature consumes the active user/session and system categories; account registration and administration remain out of scope.

## Entity Mapping

| Domain entity / table | Key fields and relationships | Invariants and derived values |
|---|---|---|
| User / `users` | `id`, `default_currency`, `time_zone`, `status`; owns personal wallets, budgets, goals, analyses, and notifications. | `time_zone` is a validated IANA zone; user identity comes from the authenticated session. |
| Category / `categories` | `id`, `type`, `archived_at`; referenced by personal transactions, budgets, and group expenses. | System-managed; income/expense type must match use; archived categories remain readable on history but cannot be selected for new activity. |
| Personal Wallet / `personal_wallets` | `id`, `user_id`, `name`, `type`, `currency_code`, `opening_balance`, `archived_at`. | Current balance is derived from opening balance, undeleted personal-ledger income/expenses, and transfers. Currency is immutable after references exist. Negative balances are preserved; opening balance is nonnegative except credit-card accounts. |
| Personal Transaction / `personal_transactions` | `id`, `wallet_id`, optional `category_id`, `type`, `scope`, `amount`, `transaction_date`, note/title, optional group-source FK, `deleted_at`, `undo_expires_at`, `request_id`, `request_hash`, `version`. | Amount is positive; VND has no fraction and USD has at most two decimal places. `PERSONAL` requires a category and no group source. `GROUP_MOVEMENT` has exactly one source and no category. Personal transaction edit/delete/7-second undo preserve identity; request retries cannot duplicate a write. |
| Transaction Attachment / `transaction_attachments` | `id`, `transaction_id`, private `storage_key`, validated MIME type, file size, sort order. | File bytes are outside PostgreSQL; every read rechecks transaction ownership and returns a short-lived authorized access path. A soft-deleted transaction retains its attachment for undo. |
| Wallet Transfer / `wallet_transfers` | `id`, `from_wallet_id`, `to_wallet_id`, amount, transfer date, request identity. | Same owner and currency; both wallets active; source has sufficient available funds; debit/credit are atomic. Append-only and excluded from income/spending. |
| Budget / `budgets` | `id`, `user_id`, `category_id`, currency, `period_type`, inclusive `period_start`/`period_end`, `limit_amount`, archive state. | Unique by owner/category/currency/period type/start. Weekly period is Monday-Sunday; monthly period is calendar month in the account time zone. Spent amount is derived from undeleted personal expenses only. |
| Savings Goal / `savings_goals` | `id`, `user_id`, name, currency, target amount, start/optional target date, archive state. | Goal owner/currency are stable once it has contributions. Archive is allowed only with zero allocated amount. |
| Savings Contribution / `savings_contributions` | `id`, `goal_id`, `wallet_id`, `type` (`ALLOCATE`/`RELEASE`), amount, entry date, request identity. | Same owner and currency; append-only. Progress is `ALLOCATE - RELEASE`; allocation reserves available wallet funds without creating an expense. |
| Expense Group / `groups` | `id`, name, currency, archive state; owns members, invitations, group wallet, expenses, and settlements. | Currency is VND or USD and cannot change after financial activity. Archived groups are read-only. |
| Group Member / `group_members` | `id`, `group_id`, optional `user_id`, `display_name`, role/status, stable `member_order`. | Exactly one active Owner; names are not identity proof. Guests have no account access. Member records with financial history are retained. |
| Group Invitation / `group_invitations` | `id`, group, creator member, optional target guest member, hashed token, expiry, usage/revocation state. | Owner-managed; accept only for the intended scope before expiry/revocation/use limit. Do not expose raw tokens in logs or URLs. |
| Group Wallet / `group_wallets` | `id`, unique `group_id`, display name. | One shared-fund ledger per group; currency inherits from group. Balance is derived from fund entries; it is not a bank account. |
| Group Fund Entry / `group_fund_entries` | `id`, wallet, optional member, optional expense, recorder, type, amount/date, request identity. | Contributions/refunds identify a member; expense entries link one group expense. Fund cannot be overdrawn. Expense and fund debit commit atomically. |
| Group Expense / `group_expenses` | `id`, group, category, creator, optional payer, amount/date, funding source, split mode, request identity. | Exactly one source: one member pays all or group fund. Group currency only. Recorded expenses are append-only and cannot create a personal expense automatically. |
| Group Expense Split / `group_expense_splits` | `id`, expense, member, final amount, input value, stable split order. | At least one cost-bearing member; allocations sum exactly to expense in smallest currency units. Equal-split remainder uses stable order. |
| Settlement / `settlements` | `id`, group, payer/receiver/recorder members, amount/date, confirmed status, request identity. | Recorded only after external payment; amount cannot exceed current debt; partial payment is allowed. Append-only and does not create personal income/expense automatically. |
| Notification / `notifications` | `id`, `user_id`, type, text, deduplication key, optional budget/group/settlement/analysis reference, read time. | Unique per user/event key; recipients and deep links are authorized again on access. In-app inbox is primary; push delivery is not guaranteed by this model. |
| Financial Analysis / `ai_analyses` | `id`, `user_id`, planned month, currency, source, generation, input/result JSON, limited-history flag, application history. | Unique per user/planned month. Persist only validated successful results; retain confirmed applications. The provider payload contains necessary aggregates and temporary references, not direct identity, user-entered names/notes, or receipts; the stored snapshot follows the database design. |

All tables use the common v1.0 `id`, `created_at`, `updated_at`, and `version` columns. Money uses exact PostgreSQL `numeric(19,2)`; event timestamps are UTC; business dates are `date`. Every FK uses restrictive delete/update behavior as defined by the database design.

## Relationships

- One user owns many personal wallets, budgets, goals, notifications, and analyses.
- One personal wallet has many personal transactions, attachments through transactions, transfers in/out, and savings contributions.
- One group has members, invitations, a single shared wallet, expenses, and settlements. The service creates the Owner and shared wallet atomically with the group.
- One group expense has one or more split rows and zero or one matching fund debit. Its funding source determines whether the payer member is present.
- One personal transaction can optionally link to exactly one group expense, settlement, or contribution/refund entry when its scope is `GROUP_MOVEMENT`.
- One savings goal has append-only allocation/release rows across compatible wallets.

## Ledger and Consistency Rules

1. Recompute balances from ledger entries; never persist a second current-balance source of truth.
2. Keep VND and USD totals separate. Validate currency precision before database numeric coercion.
3. Perform expense + splits + fund debit, both transfer sides, settlement, and savings allocation/release atomically.
4. Derive user/group ownership from authenticated relationships, not client-provided owner IDs.
5. Use the database design's row-lock order for aggregate checks and `@Version` for stale edits. Optimistic version checks do not replace locks for multi-row balance/debt/fund invariants.
6. Store request IDs and canonical payload hashes for retryable financial writes. Matching retries return the original result; a reused key with different content is a conflict.
7. Recheck savings reservations, source balance, group debt, group membership, and latest version at confirmation; require review again when changed.
8. Use the account time zone for periods and per-day analysis limits. Transaction business dates are user-entered; server event timestamps use UTC.
9. Keep soft-deleted personal transactions and receipt references for the seven-second undo window. No financial record is hard-deleted in v1.0.
10. Use stable cursor ordering `(transaction_date DESC, id DESC)` for history pages; do not load an unbounded transaction list into the client.

## Schema and Migration Boundary

The model retains the v1.0 ledger invariants and applies additive migrations for category metadata, `transaction_attachments`, and authorized group-source references; receipt bytes remain outside PostgreSQL. Group-movement writes require exactly one source and are authorized against the authenticated user's active group membership and source role. No duplicated balance column, offline outbox, or schema-level currency conversion is introduced. Any further index adjustment must be justified by measured query plans and delivered as a versioned Flyway migration. The backend must use `ddl-auto=validate`, not automatic schema creation/update.

