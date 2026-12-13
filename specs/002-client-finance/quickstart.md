# Quickstart: FinSync Client Finance

This guide covers the implemented Android and backend flows and the remaining end-to-end scenarios. The backend accepts explicitly selected, authorized group expenses, settlements, and contribution/refund entries as `GROUP_MOVEMENT` transactions; the Android editor loads eligible sources and requires an active personal wallet with matching currency. Do not treat existing build outputs or logs as validation.

## Prerequisites

- JDK 21, Android SDK/Android Studio, Docker Compose, and Python 3.10+.
- A local PostgreSQL 16 service and environment-provided credentials; use a separate disposable database for integration tests because the test fixtures truncate their tables. Never point `FINSYNC_TEST_DB_URL` at application data.
- A root `.env` file with a unique random `JWT_SECRET` of at least 32 bytes; keep it untracked and never share it.
- Register a test account from the Android sign-in screen; new accounts default to VND and UTC.
- Receipt images are stored outside PostgreSQL on a private backend path; Docker Compose persists them in the `backend_receipts` volume. Set `ATTACHMENT_STORAGE_PATH` only when overriding the local path.

## Build and Automated Tests

Install the AI-service test dependencies in a virtual environment before running its contract tests:

```sh
python3 -m venv src/ai-service/.venv
src/ai-service/.venv/bin/python -m pip install -e "src/ai-service[dev]"
```

```bash
docker compose up --build -d
cd src/backend
mvn verify
cd ../ai-service
.venv/bin/python -m pytest
cd ../mobile/android
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
```

Expected results:

- Flyway applies additive migrations; JPA validates the wallet, transaction, category, and receipt metadata schema.
- Backend API tests pass against a disposable PostgreSQL database or a disposable Testcontainers instance; they cover personal transaction validation, filtering, cursor ordering, idempotent retries, edit concurrency, undo, and receipt ownership.
- Notification service tests cover atomic event deduplication, user-scoped read state, bounded cursor pages, and current-state budget destination authorization.
- Android unit and Compose UI tests pass for loading, empty, error, validation, retry, stale-version, and notification inbox states.
- The AI-service OpenAPI test compares generated paths, operation IDs, response codes, security scheme, and core schemas with the internal contract.
- Instrumented UI tests run on a connected Android emulator. The UI tests use mocked screen callbacks and do not require the backend to be reachable.

## End-to-End Validation Scenarios

1. **Personal ledger and paging**: Create a VND wallet, record income and an expense, and query the overview and transaction list. Verify exact balance, descending cursor order, no duplicate rows across pages, and that retries with the same request ID return the same transaction. Reuse the ID with a changed payload and verify conflict. Attach a valid receipt, verify owner-only access, then test delete/undo within seven seconds and reject an expired undo.
2. **Transfer and budget**: Preview and confirm a same-currency transfer, then verify both wallet balances change atomically while income/spending do not. Add personal expenses until a budget threshold is crossed; verify one notification per threshold and matching drill-down/report totals.
3. **Notifications**: Open the authenticated inbox, page through older items, mark one as read, and open a budget alert. Confirm the destination is resolved again for the signed-in user and that an archived or inaccessible budget returns not found rather than opening stale data.
4. **Group expense and settlement**: Create a group, split an expense with a remainder, and verify allocations equal the invoice. In transaction entry, explicitly link the current member's eligible expense, confirmed settlement, or contribution/refund to a same-currency personal wallet; verify direction, source-derived amount/date, and exclusion from personal budgets/reports. Record an externally completed partial settlement and verify the remaining debt. Attempt a cross-group or over-debt action and verify no partial write.
5. **Goals and analysis**: Allocate/release funds without creating income/expense, reject spending that would consume reserved funds, and request analysis. Verify one currency, limited-history labels, no direct identity or free-text data in the AI request, confirmation before applying suggestions, fallback/error behavior, and one scheduled result per account-time-zone month.
6. **Failure and accessibility**: Interrupt a financial save after submission and retry with its original request ID; verify one ledger effect and no success before server acknowledgment. Complete the manual checks below in addition to the automated Compose test.

Group expense, settlement, budget, goal, analysis, and notification scenarios above require a running backend and disposable test account. Group movement creation must be initiated explicitly from transaction entry; saving a group expense, settlement, or fund entry does not automatically create a personal-wallet transaction.

## SC-009 Performance Measurement

The backend benchmark measures 40 authenticated HTTP responses each for overview, transaction-list, and confirmed transaction-save operations. It provides server/API timing diagnostics; use only a disposable account, wallet, and category because the write test creates 40 transactions.

```sh
export FINSYNC_PERF_BASE_URL="http://localhost:8080/api/"
export FINSYNC_PERF_BEARER_TOKEN="<short-lived token for a disposable test account>"
export FINSYNC_PERF_TRANSACTION_JSON='{"walletId":1,"categoryId":1,"type":"EXPENSE","amount":{"amount":"1","currency":"VND"},"transactionDate":"2026-06-15","title":"Performance sample"}'
cd src/backend
mvn -Dtest=ClientFinancePerformanceTest test
```

The Android instrumented latency tests measure request-to-Compose-display time for actual overview balances, a transaction-list item (or the empty state), and the confirmed transaction ID/title. They calculate p95 against the 2-second read and 3-second save targets. This harness validates response data reaching a rendered Compose node; it does not replace an end-to-end measurement through the production screen/ViewModel wiring. Run it against the same disposable environment and pass a short-lived bearer token plus the transaction JSON as instrumentation arguments:

```sh
adb shell am instrument -w \
  -e bearerToken "$FINSYNC_PERF_BEARER_TOKEN" \
  -e transactionJson "$FINSYNC_PERF_TRANSACTION_JSON" \
  com.finsync.mobile.test/androidx.test.runner.AndroidJUnitRunner
```

These benchmarks require a running API, disposable account, and connected emulator; skipped tests are not evidence that the thresholds passed. Do not use the active application account or database.

No SC-009 percentile is recorded for the current implementation run: the instrumented performance tests were skipped because no disposable bearer token, account, and transaction payload were supplied.

## Manual Accessibility Checks

Automated Compose coverage checks selected actions on the overview, transaction editor, budgets, groups, goals, and notifications at 200% font scale. This is not a complete WCAG 2.2 AA audit. Manual TalkBack, Switch Access, contrast, and full primary-flow review are required on a supported Android device before release. Record device/OS, display/font settings, flows checked, and defects here after performing the review. Those device-based checks were not run in the current implementation environment.

## API Smoke Test

Register or sign in through the Android app, which stores the access token using Android Keystore-backed encryption. With the API running locally, `GET /api/v1/overview` should return only the authenticated user's data. Use the [client API contract](contracts/client-finance.openapi.yaml) and [internal AI-service contract](contracts/ai-service.openapi.yaml) for request schemas and expected conflict, validation, authorization, throttling, and service-error behavior. Never put tokens in URLs or logs.

