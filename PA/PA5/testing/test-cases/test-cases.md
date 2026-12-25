# FinSync PA5 - Functional Test Cases
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa | Edited by: Vuong Dac Gia Khiem*

## Scope and execution rules
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa | Edited by: Vuong Dac Gia Khiem*

- Backend base: `http://127.0.0.1:8080/api/v1`, Docker project `finsync-pa5`. For app-level testing use the integrated Android app and Admin Web; use Postman/Swagger and database read-only checks to corroborate UI results.
- Use synthetic accounts only. Register and log in to obtain bearer tokens; retrieve valid category IDs from `/categories?type=EXPENSE` or `INCOME`. Create an isolated account per fixture unless a case explicitly continues a previous case. Keep the seeded Alice/Bob/Charlie rehearsal accounts unchanged. Use server mode (Get started, Server groups / Server savings goals), never local fixtures. Verify authentication before each dependent case. Use unique wallet/group names and a new UUID requestId for every new write except replay tests. Preserve the original request body for idempotency checks. Do not share tokens or passwords in evidence.
- Dates are fixed reproducible fixtures in 2026; for AI use the current plan month and corresponding previous/baseline months if executing later. For budget transactions use dates within the stated period; use a funded wallet with adequate available balance.
- Group setup: create a VND group with `guestMemberNames` B and C, obtain member IDs from response. For each expense use `categoryId`, `title`, `expenseDate`, `fundingSource=MEMBERS`, `paidByMemberId=A`, `amount`, `splitMode`, `splits` with each `memberId` and `inputValue` as appropriate (EQUAL omit or null; other modes use numeric values). For transaction fixtures use `walletId`, `categoryId`, `type`, `amount`, `transactionDate`, `requestId`, `title`; use PERSONAL scope unless specified otherwise; GROUP_MOVEMENT requires exactly one source ID, no categoryId. Monetary response fields are decimal strings; compare their numeric value. Create budgets with category, currencyCode, periodType, referenceDate and limitAmount.
- AI real-service and Admin UI cases require integrated services; provision a test administrator through the approved bootstrap mechanism, never by modifying a real user's privileges. A BASIC response is not proof of real LLM execution. Use an isolated QA instance and team-approved capture for outbound payload inspection.
- Record actual result, Pass/Fail, tester, execution date and evidence reference in the workbook after execution. Blocked/not-run cases remain separate from Pass/Fail and must be executed once dependencies are available. Link every genuine failure to a defect ID, retest after fixes, and retain initial failure history. For REF-13/15/16/19 unresolved contract questions, retain the specified requirement and record runtime behavior separately; do not mark contract conformance Pass until reconciled. Static findings are not execution failures.

| Use Case | Feature | Planned cases |
|---|---|---:|
| UC-CLI-02 | Manage Personal Wallets | 10 |
| UC-CLI-08 | View Budget Status | 10 |
| UC-CLI-11 | Add and Split Group Expense | 10 |
| UC-DL-13 | Generate Financial Reports on Demand or Automatically | 10 |
| UC-AI-01 | Generate AI Financial Analysis (On Demand) | 10 |
| UC-ADM-03 | Lock and Unlock User Account | 10 |
| **Total** | **6 use cases** | **60** |

Scope is the six selected use cases. Transactions, savings, smart debt and other admin operations still require separate integration/regression coverage where applicable; this document does not claim exhaustive coverage or scheduled-report execution. See refinement register for source discrepancies.

## 1. UC-CLI-02 - Manage Personal Wallets
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Design references:** PersonalFinanceApiTests; PersonalBalanceMathTests; BudgetAndSavingsApiTests; PA5 contract /wallets; runtime OpenAPI and WalletController/WalletServiceImpl.

### TC-001 - Create CASH wallet
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Register/login as a new regular QA user. POST name=QA Cash, type=CASH, currencyCode=VND, openingBalance=5000000. Save returned ID; refresh wallet list.
API: POST /wallets; GET /wallets (wallets[])

**Expected result:** 201; id returned exists in GET wallets[]. currentBalance=5000000, reservedBalance=0, availableBalance=5000000 (numeric comparison of decimal strings).

**Reference / remark:** PA5 quickstart M2; basic flow. Static review b17c7bb.

### TC-002 - Create BANK wallet
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Create BANK wallet QA Bank, VND, openingBalance 1000000. Open details.
API: POST /wallets; GET /wallets/{id}

**Expected result:** 201; BANK, VND and balance 1000000; persists after refresh.

**Reference / remark:** PersonalFinanceApiTests. Static review b17c7bb.

### TC-003 - Create CREDIT_CARD wallet
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Create CREDIT_CARD wallet QA Card, VND, openingBalance 0. Open details.
API: POST /wallets; GET /wallets/{id}

**Expected result:** 201; type CREDIT_CARD; balance 0.

**Reference / remark:** PersonalFinanceApiTests. Static review b17c7bb.

### TC-004 - Reject negative CASH opening balance
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Record wallets[] count on a fresh account. POST name=QA Negative, type=CASH, currencyCode=VND, openingBalance=-1000; refresh list.
API: GET /wallets; POST /wallets; GET /wallets

**Expected result:** Required: reject negative CASH and do not create wallet. PA5 quickstart expects 422; current PersonalBalanceSupport uses 400 VALIDATION_ERROR (openingBalance). Record exact status and unchanged count; REF-13 requires Nhat/Long decision before acceptance.

**Reference / remark:** REF-13: spec 422 vs code 400; PersonalBalanceSupport.validateOpeningBalance, ApiException.invalid.. Static review b17c7bb.

### TC-005 - Allow negative CREDIT_CARD opening balance
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Create CREDIT_CARD wallet QA Debt, VND, openingBalance -100000. Read wallet details.
API: POST /wallets; GET /wallets/{id}

**Expected result:** 201; current balance -100000; negative sign retained.

**Reference / remark:** PersonalBalanceMathTests. Static review b17c7bb.

### TC-006 - Reject missing name
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Record wallet count. Try saving a CASH wallet with missing name, VND and balance 10000.
API: GET /wallets; POST /wallets (omit name); GET /wallets

**Expected result:** 400 VALIDATION_ERROR for missing name via API; UI must not create invalid wallet; unchanged wallets[] count.

**Reference / remark:** PA3 UC-CLI-02 EF; PA5 contract. Static review b17c7bb.

### TC-007 - Edit wallet without changing identity
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Create CASH VND wallet with 100000; record id and version. PATCH with {"version":<current version>,"name":"QA Renamed"}. GET same ID and save old version for TC-008.
API: POST /wallets; PATCH /wallets/{id}; GET /wallets/{id}

**Expected result:** 200; same ID and balance; updated name; version advances.

**Reference / remark:** PA3 UC-CLI-02 AF; PATCH /wallets/{walletId}. Static review b17c7bb.

### TC-008 - Reject stale wallet version
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Use a wallet just edited. Submit another PATCH with its pre-edit version and a different name.
API: PATCH /wallets/{id}; GET /wallets/{id}

**Expected result:** 409 WALLET_VERSION_CONFLICT; saved name, version and balance unchanged.

**Reference / remark:** PA5 quickstart error matrix. Static review b17c7bb.

### TC-009 - Archive and restore wallet
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Create a wallet with 100000 VND and no reserve. Archive it; refresh active list; unarchive via UI or POST /wallets/{id}/unarchive.
API: POST /wallets/{id}/archive; GET /wallets?includeArchived=true; POST /wallets/{id}/unarchive; GET /wallets

**Expected result:** 200 for archive/unarchive; archived=true visible with includeArchived=true, absent in default list; after restore archived=false, same ID/balance, no duplicate.

**Reference / remark:** PA3 AF; PA5 wallet contract. Static review b17c7bb.

### TC-010 - Reject archive with reserved savings
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh CASH VND wallet with openingBalance=5000000; create goal name=QA Reserve, currencyCode=VND, targetAmount=5000000, startDate=2026-12-01. POST contribution with new UUID requestId, walletId, type=ALLOCATE, amount=4500000, entryDate=2026-12-08. Attempt wallet archive; GET wallet.
API: POST /wallets; POST /savings-goals; POST /savings-goals/{id}/contributions; POST /wallets/{id}/archive; GET /wallets/{id}

**Expected result:** 409 WALLET_HAS_SAVINGS_RESERVE; archived=false, reservedBalance=4500000, availableBalance=500000.

**Reference / remark:** PA5 quickstart M3; savings integration. Static review b17c7bb.

## 2. UC-CLI-08 - View Budget Status
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Design references:** BudgetAndSavingsApiTests; BudgetAndSavingsMathTests; NotificationApiTests; PA5 quickstart M3/M4.

### TC-011 - View unused budget
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** New user, CASH VND wallet funded 5000000; create Food budget with active EXPENSE categoryId, currencyCode=VND, periodType=MONTHLY, referenceDate=2026-12-08, limitAmount=1000000 and title=QA Food. Read budget by ID.
API: POST /budgets; GET /budgets/{id}

**Expected result:** 201 create, 200 read; spentAmount=0, remainingAmount=1000000, usagePercent=0; alertLevel=OK.

**Reference / remark:** PA3 BF; budget math. Static review b17c7bb.

### TC-012 - Below warning threshold
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Use TC-011 budget (zero spending). Post PERSONAL Food EXPENSE 790000 on 2026-12-08 with fresh requestId. Read budget and notifications.
API: POST /transactions; GET /budgets/{id}; GET /notifications

**Expected result:** spent 790000; remaining 210000; 79%; OK; no threshold notification.

**Reference / remark:** BudgetAndSavingsMathTests; boundary extension. Static review b17c7bb.

### TC-013 - Exactly 80 percent
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Continue TC-012: add Food expense 10000 in same month. Read budget and unread notifications.
API: POST /transactions; GET /budgets/{id}; GET /notifications

**Expected result:** spent 800000; remaining 200000; 80%; WARNING; one BUDGET_80 for this budget.

**Reference / remark:** BudgetAndSavingsMathTests; NotificationApiTests. Static review b17c7bb.

### TC-014 - At 99 percent
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Continue TC-013: add Food expense 190000. View budget and notifications.
API: POST /transactions; GET /budgets/{id}; GET /notifications

**Expected result:** spent 990000; remaining 10000; 99%; WARNING; no second BUDGET_80.

**Reference / remark:** Boundary extension. Static review b17c7bb.

### TC-015 - Exactly 100 percent
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Continue TC-014: add Food expense 10000. Read budget and notifications.
API: POST /transactions; GET /budgets/{id}; GET /notifications

**Expected result:** spent 1000000; remaining 0; 100%; EXCEEDED; one BUDGET_100.

**Reference / remark:** BudgetAndSavingsMathTests. Static review b17c7bb.

### TC-016 - Above 100 percent
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Continue TC-015: add Food expense 100000. View budget.
API: POST /transactions; GET /budgets/{id}

**Expected result:** spent 1100000; 110% (not capped); EXCEEDED; budget deficit is 100000.

**Reference / remark:** BudgetAndSavingsApiTests. Static review b17c7bb.

### TC-017 - Deduplicate notifications
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Continue TC-016: add 10000 Food expense; refresh complete notification list twice (paginate if necessary). Filter by budgetId/dedupKey, including read notifications.
API: POST /transactions; GET /notifications?size=100; GET /budgets/{id}

**Expected result:** One BUDGET_80 (budget:{id}:80) and one BUDGET_100 (budget:{id}:100); 111% usage; duplicates do not appear on repeated reads/writes.

**Reference / remark:** NotificationApiTests. Static review b17c7bb.

### TC-018 - Exclude noncontributing transactions
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh VND user/wallet (5000000) and Food budget (1000000). Add Food PERSONAL expense 100000 and different category PERSONAL expense 200000. Create member-funded Food group expense 300000 with owner as payer, then link a GROUP_MOVEMENT EXPENSE 300000 using groupExpenseId, categoryId omitted, same date. Read budget and drilldown.
API: POST /groups; POST /groups/{id}/expenses; POST /transactions; GET /budgets/{id}/transactions

**Expected result:** 200; spentAmount=100000, usagePercent=10; drilldown contains only the matching Food PERSONAL expense (category and GROUP_MOVEMENT exclusions).

**Reference / remark:** BudgetAndSavingsApiTests; PA3 drill-down. Static review b17c7bb.

### TC-019 - Period boundaries and deleted expense
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh VND Food budget for Dec 2026. With funded wallet post Food PERSONAL expenses 20000 on Nov 30, 30000 on Dec 1 and 40000 on Dec 2; DELETE last ID. Read December budget and drilldown.
API: POST /transactions; DELETE /transactions/{id}; GET /budgets/{id}

**Expected result:** Only 30000 counts; period Dec 1-31; deleted and November expenses excluded.

**Reference / remark:** BudgetAndSavingsApiTests; boundary extension. Static review b17c7bb.

### TC-020 - Empty budget state
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** New user without a budget. Open Budget screen and GET /budgets for selected month.
API: GET /budgets?currencyCode=VND&periodType=MONTHLY&activeOn=2026-12-08

**Expected result:** 200 with empty array and empty server UI state, no invented limit/usage.

**Reference / remark:** PA3 UC-CLI-08 EF. Static review b17c7bb.

## 3. UC-CLI-11 - Add and Split Group Expense
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Design references:** GroupExpenseApiTests; ExpenseSplitCalculatorTests; PA4 quickstart scenario 3.

### TC-021 - Equal split divisible
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh owner A creates VND group, guestMemberNames=[B,C]. Get member UUIDs. POST MEMBERS expense 90000 paid by A, EQUAL splits ordered A/B/C; omit inputValue or use null. Reload expense.
API: POST /groups; GET /groups/{id}/members; POST /groups/{id}/expenses; GET /groups/{id}/expenses/{expenseId}

**Expected result:** 201; each owes allocated share 30000; total 90000.

**Reference / remark:** PA4 scenario 3. Static review b17c7bb.

### TC-022 - Equal split remainder
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Reuse group; fresh UUID requestId; amount 100000, MEMBERS/EQUAL, splits ordered A/B/C with inputValue null/omitted. Reload expense.
API: POST /groups/{id}/expenses; GET /groups/{id}/expenses/{expenseId}

**Expected result:** 201; 33334,33333,33333; sum 100000; persisted values agree.

**Reference / remark:** GroupExpenseApiTests. Static review b17c7bb.

### TC-023 - Exact split
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** New requestId; amount 100000, EXACT inputValue 50000,30000,20000.
API: POST /groups/{id}/expenses; GET /groups/{id}/expenses/{expenseId}

**Expected result:** 201; saved splits match inputs; sum 100000.

**Reference / remark:** ExpenseSplitCalculatorTests. Static review b17c7bb.

### TC-024 - Percentage split
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** New requestId; amount 100000, PERCENTAGE inputValue 33.33,33.33,33.34.
API: POST /groups/{id}/expenses; GET /groups/{id}/expenses/{expenseId}

**Expected result:** 201; 33330,33330,33340; sum 100000.

**Reference / remark:** ExpenseSplitCalculatorTests. Static review b17c7bb.

### TC-025 - Shares split
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** New requestId; amount 60000, SHARES inputValue 1,2,3.
API: POST /groups/{id}/expenses; GET /groups/{id}/expenses/{expenseId}

**Expected result:** 201; 10000,20000,30000; sum 60000.

**Reference / remark:** ExpenseSplitCalculatorTests. Static review b17c7bb.

### TC-026 - Reject invalid exact allocation
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Record expense totalElements. New requestId; amount 100000, EXACT inputs 50000,30000,10000. Reload list.
API: GET /groups/{id}/expenses; POST /groups/{id}/expenses; GET /groups/{id}/expenses

**Expected result:** 400 VALIDATION_ERROR (splits); totalElements unchanged; no expense/splits persisted.

**Reference / remark:** REF-14: PA4 backend-api.yaml 400; ExpenseSplitCalculator EXACT.. Static review b17c7bb.

### TC-027 - Reject percentage sum not 100
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Record expense totalElements. New requestId; amount 100000, PERCENTAGE inputs 30,30,30. Reload list.
API: GET /groups/{id}/expenses; POST /groups/{id}/expenses; GET /groups/{id}/expenses

**Expected result:** 400 VALIDATION_ERROR (splits); totalElements unchanged; no expense/splits persisted.

**Reference / remark:** REF-14: PA4 contract 400; ExpenseSplitCalculator PERCENTAGE.. Static review b17c7bb.

### TC-028 - Reject zero share weight
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Record expense totalElements. New requestId; amount 60000, SHARES weights 1,0,3. Reload list.
API: GET /groups/{id}/expenses; POST /groups/{id}/expenses; GET /groups/{id}/expenses

**Expected result:** 400 VALIDATION_ERROR (splits[1].inputValue or equivalent field); totalElements unchanged; no expense/splits persisted.

**Reference / remark:** REF-14: PA4 contract 400; ExpenseSplitCalculator SHARES.. Static review b17c7bb.

### TC-029 - Replay identical expense request
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** POST 100000 MEMBERS/EQUAL expense with fixed UUID; preserve every body field and split order (null/omitted inputValue). Record id and totalElements; replay identical JSON.
API: POST /groups/{id}/expenses twice; GET /groups/{id}/expenses

**Expected result:** 201 replay; same expense ID; only one persisted expense; no duplicated splits.

**Reference / remark:** GroupExpenseApiTests; PA4 idempotency refinement. Static review b17c7bb.

### TC-030 - Reject conflicting requestId
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Reuse TC-029 UUID and body, changing only amount to 120000. Submit; reload original expense.
API: POST /groups/{id}/expenses; GET /groups/{id}/expenses/{expenseId}

**Expected result:** 409 IDEMPOTENCY_CONFLICT; original ID, amount 100000 and splits unchanged; no extra record.

**Reference / remark:** GroupExpenseApiTests. Static review b17c7bb.

## 4. UC-DL-13 - Generate Financial Reports on Demand or Automatically
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Design references:** ReportApiTests; ReportAnalyticsAndExportTests; PA5 quickstart M5.

### TC-031 - Generate personal cashflow
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** New user: BANK VND 5000000. Record Dec 1 income 1000000 and Dec 2 Food expense 300000. Request Dec 1-31 cashflow.
API: GET /reports/personal/cashflow?fromDate=2026-12-01&toDate=2026-12-31&currencyCode=VND

**Expected result:** 200; currencies[] VND totalIncome=1000000, totalExpense=300000, netCashflow=700000; opening balance excluded.

**Reference / remark:** ReportApiTests. Static review b17c7bb.

### TC-032 - Category totals and currencies
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Use TC-031 fixture; create USD CASH wallet with openingBalance=200, record USD Food PERSONAL expense 50 on Dec 2. Request report without currencyCode; compare each currency row and category breakdown.
API: GET /reports/personal/cashflow?fromDate=2026-12-01&toDate=2026-12-31 (omit currencyCode)

**Expected result:** 200; currencies[] VND totalExpense=300000, USD=50; Food expenseByCategory equals each currency total; no cross-currency summation.

**Reference / remark:** ReportApiTests; UC-DL-13 AF-03. Static review b17c7bb.

### TC-033 - Compare monthly spending
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Use TC-031 user; add Nov 15 VND Food expense 200000. Request GET /reports/personal/mom?month=2026-12&currencyCode=VND.
API: GET /reports/personal/mom?month=2026-12&currencyCode=VND

**Expected result:** 200; expenseGrowthPercent="50.00", expenseDelta="100000.00" (numeric equivalents).

**Reference / remark:** ReportApiTests. Static review b17c7bb.

### TC-034 - Zero baseline comparison
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Same user: no November income. Request same MoM report.
API: GET /reports/personal/mom?month=2026-12&currencyCode=VND

**Expected result:** 200; incomeGrowthPercent is JSON null; no divide-by-zero or fabricated growth.

**Reference / remark:** ReportApiTests. Static review b17c7bb.

### TC-035 - Filter and exclude deleted expense
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Use same user. Add Dec 2 expense 999000 then delete. Request Dec 2 only, VND.
API: DELETE /transactions/{id}; GET /reports/personal/cashflow?fromDate=2026-12-02&toDate=2026-12-02&currencyCode=VND

**Expected result:** 200; VND totalExpense=300000, totalIncome=0; deleted and dates outside Dec 2 excluded.

**Reference / remark:** ReportApiTests; date refinement. Static review b17c7bb.

### TC-036 - Empty reporting range
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Request Jan 1-31 2025, VND, for same user.
API: GET /reports/personal/cashflow?fromDate=2025-01-01&toDate=2025-01-31&currencyCode=VND

**Expected result:** 200; VND totalIncome=0, totalExpense=0, netCashflow=0; clear empty state.

**Reference / remark:** ReportApiTests. Static review b17c7bb.

### TC-037 - Reject reversed dates
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Request fromDate=2026-12-31 and toDate=2026-12-01.
API: GET /reports/personal/cashflow?fromDate=2026-12-31&toDate=2026-12-01&currencyCode=VND

**Expected result:** 400 VALIDATION_ERROR (toDate); no report returned.

**Reference / remark:** ReportAnalyticsAndExportTests. Static review b17c7bb.

### TC-038 - Export PDF
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Request Dec 1-31 personal export format=PDF, VND; save and open file. Compare with current report.
API: GET /reports/personal/export?fromDate=2026-12-01&toDate=2026-12-31&currencyCode=VND&format=PDF

**Expected result:** 200 application/pdf; Content-Disposition .pdf, Cache-Control: no-store, valid %PDF header; readable period and totals matching report.

**Reference / remark:** ReportApiTests; PDF inspection. Static review b17c7bb.

### TC-039 - Export Excel
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Use TC-031 fixture. GET export with format=EXCEL per runtime OpenAPI, save and open .xlsx; repeat same request with format=XLSX per Spec Kit (record both separately). Compare exported totals with cashflow.
API: GET /reports/personal/export?fromDate=2026-12-01&toDate=2026-12-31&currencyCode=VND&format=EXCEL; repeat with XLSX for contract check

**Expected result:** EXCEL (runtime): 200 OOXML MIME, .xlsx attachment, PK signature; opens in Excel with matching totals. XLSX (spec): should export as specified but runtime enum predicts 400 VALIDATION_ERROR. Record both and mark contract discrepancy pending REF-15; do not treat functional EXCEL success as spec conformance.

**Reference / remark:** REF-15: OpenAPI format enum PDF/EXCEL; ReportExportFormat.java; PA5 spec XLSX.. Static review b17c7bb.

### TC-040 - Reject unauthorized group report
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Create group with owner A and guest B; separate outsider login. Request /reports/groups/{groupId}/summary as outsider.
API: GET /reports/groups/{groupId}/summary

**Expected result:** 403; no group totals or member data exposed.

**Reference / remark:** ReportApiTests. Static review b17c7bb.

## 5. UC-AI-01 - Generate AI Financial Analysis (On Demand)
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Design references:** AiAdvisoryApiTests; AiAdvisoryEngineTests; PA5 quickstart M7; AI contract.

### TC-041 - Generate real AI analysis
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh QA user with funded VND wallet; seed Oct and Nov income 5000000 each and Nov Food expense 1500000. Confirm provider configured and approved for testing. POST {"month":"2026-12","currencyCode":"VND","regenerate":false}. Read result and AI_READY notification.
API: POST /ai/analyses; GET /ai/analyses/2026-12; GET /notifications

**Expected result:** 200 source=AI, generationNumber=1; result reflects seeded data, valid known category references and suggestions, AI_READY; suggested totals + savings reserve within applicable positive income baseline. BASIC alone does not satisfy real-AI case; mark blocked if provider setup missing.

**Reference / remark:** REF-17: AiAdvisoryServiceImpl; FastAPI provider config; provider confirmation needed from Hoa.. Static review b17c7bb.

### TC-042 - Reject insufficient data
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh user with absolutely no November personal transactions or group shares. POST month=2026-12, currencyCode=VND, regenerate=false; then GET analysis for month.
API: POST /ai/analyses; GET /ai/analyses/2026-12

**Expected result:** 422 INSUFFICIENT_FINANCIAL_DATA; GET month returns 404 AI_ANALYSIS_NOT_FOUND; no fabricated result.

**Reference / remark:** AiAdvisoryApiTests. Static review b17c7bb.

### TC-043 - Limited history
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh user with Nov income 5000000 and Nov Food expense 1500000 only; no Aug-Oct activity. Generate December analysis.
API: POST /ai/analyses

**Expected result:** 200; limitedHistory=true, baselineMonthCount=0 (Aug-Oct empty); UI indicates limited history. Record source AI/BASIC.

**Reference / remark:** AiAdvisoryApiTests. Static review b17c7bb.

### TC-044 - Validate anomaly data
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh user: seed Sep/Oct Food 1000000/month and Nov Food 3000000 with adequate income/wallet funds; November Food budget limit 2000000. Generate Dec analysis and compare ledger, inputSnapshot and anomalies.
API: POST /ai/analyses

**Expected result:** 200; inputSnapshot and relevant anomaly ground Food spending=3000000 and limit=2000000, baseline average=1000000 from Sep/Oct. Verify category/amount against ledger; record source. BASIC expected OVER_BUDGET; real AI may use another valid grounded anomaly.

**Reference / remark:** AiAdvisoryEngineTests; functional correctness; live AI required. Static review b17c7bb.

### TC-045 - Reuse stored analysis
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Use successful TC-041 result, or create a separate valid-data fixture if live-provider case is blocked. POST same month/currency, regenerate=false; compare id and generationNumber. BASIC is acceptable for caching only.
API: POST /ai/analyses twice (regenerate=false)

**Expected result:** 200; same id/generationNumber, cached request does not consume generation quota. Probe quota in TC-047.

**Reference / remark:** REF-17: cached path before quota consumption; independent of live AI availability.. Static review b17c7bb.

### TC-046 - Regenerate analysis
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Reuse TC-045 fixture with available quota. POST same month/currency, regenerate=true once. GET stored analysis. Compare generationNumber and id.
API: POST /ai/analyses (regenerate=true); GET /ai/analyses/2026-12

**Expected result:** 200; same analysis ID, generationNumber +1, GET returns updated stored result.

**Reference / remark:** AiAdvisoryApiTests. Static review b17c7bb.

### TC-047 - Enforce daily generation quota
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh user with prior-month activity and zero generation count, AI_DAILY_LIMIT=5. Generate once, regenerate four times on same user-local date, then attempt sixth regeneration. Send cached request regenerate=false afterwards.
API: POST /ai/analyses (1 new + 4 regenerations + 1 over quota); cached POST

**Expected result:** First five generations succeed; sixth 429 AI_RATE_LIMIT_EXCEEDED; cached regenerate=false still 200, generationNumber=5 and same id.

**Reference / remark:** REF-17: AiRateLimiter; AI_DAILY_LIMIT=5; isolated user and same local day.. Static review b17c7bb.

### TC-048 - Anonymize outbound AI input
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Use synthetic group, category, goal, notes and user names/UUIDs; on isolated approved AI-service stub capture Backend request body during POST generation. Check body (not stored inputSnapshot); restore original service configuration. Do not publish internal token.
API: POST /ai/analyses; inspect internal POST /api/v1/advisory/analyze at approved test stub

**Expected result:** Outbound body contains aggregate metrics and CAT_/GOAL_ aliases; no user IDs, original names/category IDs/goal IDs or private notes. Stored internal inputSnapshot is not outbound payload evidence. Blocked if approved capture unavailable.

**Reference / remark:** REF-18: AiAdvisoryEngine.anonymizeForExternalAi; capture on isolated instance only.. Static review b17c7bb.

### TC-049 - BASIC fallback
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** On isolated QA stack (not rehearsal), confirm provider is absent or deliberately unavailable, with valid prior-month activity and unused quota. Generate analysis. Restore any changed service/provider config after check.
API: POST /ai/analyses with provider unavailable; GET /ai/analyses/2026-12

**Expected result:** 200 source=BASIC, actual-data-derived deterministic result and appropriate UI label; AI service health alone or BASIC is not proof of live AI.

**Reference / remark:** REF-17: FastAPI returns 503 missing provider; Java fallback BASIC.. Static review b17c7bb.

### TC-050 - No automatic budget mutation
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh user with valid prior-month data and budget list recorded. Generate analysis; view suggestions without pressing Apply/Confirm. Reload same budget selection and compare IDs, limits and count.
API: GET /budgets; POST /ai/analyses; GET /budgets (no /apply)

**Expected result:** Budget ids, limits and count unchanged; no /apply request or applicationHistory mutation without explicit confirmation.

**Reference / remark:** UC-AI-01 generation flow; integration guardrail. Static review b17c7bb.

## 6. UC-ADM-03 - Lock and Unlock User Account
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Design references:** AdminApiTests; ProductionHardeningApiTests; PA5 quickstart M6.

### TC-051 - Lock valid user
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Admin A signs in; create fresh ordinary QA victim V with active session. In Users, lock V with reason Policy breach; confirm and reload; inspect API response/audit if needed.
API: Admin Web Users; POST /admin/users/{userId}/lock; GET /admin/users

**Expected result:** 200; LOCKED, lockReason stored, lockedAt populated; Admin UI Locked badge. Audit USER_LOCK.

**Reference / remark:** AdminApiTests. Static review b17c7bb.

### TC-052 - Reject blank lock reason
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh active QA victim. Try blank reason via UI; separately send {"reason":"   "} as Admin to lock endpoint. Reload user and audit.
API: Admin Web + POST /admin/users/{userId}/lock

**Expected result:** UI blocks empty or displays rejection; API whitespace returns 400 VALIDATION_ERROR; status ACTIVE, no USER_LOCK.

**Reference / remark:** REF-19: LockUserRequest @NotBlank, screens.tsx required/maxLength=500; short reason legacy requirement unresolved.. Static review b17c7bb.

### TC-053 - Cancel locking
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Admin opens lock modal for active test user, enters valid reason then cancels. Reload list and audit.
API: Admin Web Cancel; GET /admin/users; GET /admin/audit-logs?targetUserId={userId}

**Expected result:** No lock request/mutation; user stays ACTIVE and no USER_LOCK event for this attempt.

**Reference / remark:** PA3 UC-ADM-03 AF; UI required. Static review b17c7bb.

### TC-054 - Prevent administrator self-lock
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** In Admin Web verify own row says Your account and no lock action. Direct API as admin with own userId and reason Test self lock.
API: Admin Web current user; POST /admin/users/{adminId}/lock

**Expected result:** No Admin Web lock action on own row; direct API 409 CANNOT_LOCK_SELF; active admin unchanged.

**Reference / remark:** AdminApiTests. Static review b17c7bb.

### TC-055 - Reject regular user lock attempt
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Regular user attempts POST /admin/users/{otherUserId}/lock with valid reason.
API: POST /admin/users/{userId}/lock (USER token)

**Expected result:** 403; target status unchanged, no admin mutation or USER_LOCK event.

**Reference / remark:** AdminApiTests; RBAC extension. Static review b17c7bb.

### TC-056 - Invalidate existing access token
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Fresh ordinary victim V; obtain unexpired access and refresh token, ensure GET /wallets is 200. Lock V as admin. Immediately request GET /wallets with old token and /auth/refresh with old refresh; measure elapsed time after successful lock. Preserve tokens locally for TC-060, never screenshot them.
API: POST /admin/users/{userId}/lock; GET /wallets (victim old access token); POST /auth/refresh

**Expected result:** No protected data and no refresh tokens; immediate lock enforcement. Spec/quickstart expects 403 ACCOUNT_LOCKED in <2s. AdminService revokes sessions; SessionValidator checks revocation first (401 UNAUTHORIZED possible); AdminApiTests accepts 401/403. Record exact status, code and elapsed time; REF-16 pending.

**Reference / remark:** REF-16: SessionValidator + AdminServiceImpl + AdminApiTests; PA5 quickstart 403.. Static review b17c7bb.

### TC-057 - Reject locked-user login
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Keep V from TC-056 locked. Attempt fresh POST login (correct credentials, clientType=MOBILE).
API: POST /auth/login (locked victim, correct credentials)

**Expected result:** 403 ACCOUNT_LOCKED with correct credentials; no access/refresh tokens issued.

**Reference / remark:** AccountServiceImpl.requireActive; login with correct credentials.. Static review b17c7bb.

### TC-058 - Verify administrative audit
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** As admin query audit log action=USER_LOCK and targetUserId of TC-056 victim. Inspect content row and beforeData/afterData.
API: GET /admin/audit-logs?action=USER_LOCK&targetUserId={victimId}

**Expected result:** 200; content contains USER_LOCK with correct adminUserId, targetUserId and reason; beforeData ACTIVE, afterData LOCKED; no passwordHash/token/secret.

**Reference / remark:** AdminApiTests; AdminAuditSupportTests. Static review b17c7bb.

### TC-059 - Unlock victim and allow login
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** Admin unlocks V from TC-056/057 with reason Verified owner. Reload user and login again on V, preserve new session; query USER_UNLOCK audit.
API: POST /admin/users/{victimId}/unlock; POST /auth/login; GET /admin/audit-logs?action=USER_UNLOCK&targetUserId={victimId}

**Expected result:** 200; ACTIVE, lockReason/lockedAt null; fresh victim login 200; USER_UNLOCK audit with correct target.

**Reference / remark:** AdminApiTests. Static review b17c7bb.

### TC-060 - Reject reuse of revoked refresh token
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

**Test steps / data:** After TC-059, submit refreshToken issued before TC-056. Validate new victim access token separately using GET /wallets.
API: POST /auth/refresh (old victim refresh token); GET /wallets (new access token)

**Expected result:** 401 INVALID_REFRESH_TOKEN; no new tokens from revoked refresh; valid new access still returns 200.

**Reference / remark:** AccountServiceImpl.invalidRefresh; AdminApiTests.. Static review b17c7bb.

## Source references
*Performed by: Vuong Dac Gia Khiem | Reviewed by: Ngo Thai Hoa  | Edited by: Pending confirmation*

- PA5-2026.pdf, pp. 1-2 and 4-5.
- PA/PA3/use-cases/ (six use cases listed above).
- specs/001-finsync-core-system/; specs/002-group-expense-debt-simplification/; specs/003-personal-finance-admin-ai/ (spec.md, quickstart.md, contracts/backend-api.yaml, AI contract).
- src/backend/src/test/java/com/finsync/ (exported Java test classes at main b17c7bb).
- FinSync-PA5-OpenAPI.json (runtime /v3/api-docs export); FinSync-PA5-QA-Code.zip (main b17c7bb); FinSync-PA5-SpecKit-Latest.zip (origin/documentation export).
- Local PA3/PA4 QA archive (docs/test/).
