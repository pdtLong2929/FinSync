# FinSync - Test Report

**FinSync | Group 04 | PA5-17**  
**Tester:** Vuong Dac Gia Khiem  
**Report date:** 24/12/2026  
**Test period / environment:** 23–24/12/2026; QA stack (initial execution + local fix-branch retest)

**Revision status:** Pre-merge retest update; not final main-branch release sign-off.

## 1. Test Summary

Latest recorded execution on the QA stack (including the local fix branch):

| Use case ID | Feature | Total | PASS | FAIL | BLOCKED | PENDING |
| --- | --- | --- | --- | --- | --- | --- |
| UC-CLI-02 | Manage Personal Wallets | 10 | 9 | 0 | 0 | 1 |
| UC-CLI-08 | View Budget Status | 10 | 10 | 0 | 0 | 0 |
| UC-CLI-11 | Add and Split Group Expense | 10 | 10 | 0 | 0 | 0 |
| UC-DL-13 | Generate Financial Reports | 10 | 9 | 1 | 0 | 0 |
| UC-AI-01 | Generate AI Financial Analysis | 10 | 9 | 0 | 0 | 1 |
| UC-ADM-03 | Lock and Unlock Account | 10 | 10 | 0 | 0 | 0 |
| TOTAL |  | 60 | 57 | 1 | 0 | 2 |

| Metric | Result |
| --- | --- |
| Cases addressed | 60 |
| Not run | 0 |
| Pass rate / total | 95.0% |
| Pass rate / conclusive | 98.3% |
| Disposition | OPEN — pre-merge / conditional |
| Defects / contract issues | 4 |
| Confirmed fixed defects | 2 fixes locally retested; 0 closed on main |

### Execution milestones

| Milestone | Total | PASS | FAIL | BLOCKED | PENDING | Pass rate / total |
| --- | --- | --- | --- | --- | --- | --- |
| Initial execution (23–24/12; historical) | 60 | 56 | 1 | 2 | 1 | 93.3% |
| Local fix-branch retest (24/12; current) | 60 | 57 | 1 | 0 | 2 | 95.0% |
| Conditional target if TC-048 full scope is verified and other results hold | 60 | 58 | 1 | 0 | 1 | 96.7% |

### Open items & scope

- TC-004: 400 vs 422 contract — pending BE decision.
- TC-039: EXCEL works; XLSX rejected — open contract defect.
- TC-041: real Gemini provider succeeded on local fix branch; retest on merged main pending. TC-048: mock-provider capture passed the tested privacy checks (1 request, 0 matches); savings-goal/GOAL_ alias coverage and full literal-ID checks remain pending.
- API-only scope: TC-043, TC-049 and TC-050; UI verification outstanding. TC-036 API empty result.
- TC-031A and TC-054A: inconsistent screenshot response body; recapture supporting checks.
- B003/B004: fixes prepared in the same PR and locally retested; merge and main-branch verification pending. TC-046 regeneration reported passing after clean-fixture retest; retain its original PASS.

**Assessment: 60/60 cases addressed; 57 PASS, 1 FAIL, 2 PENDING on the current QA record. 58 PASS is conditional on TC-048 full-scope verification. This is not a main-branch sign-off; also resolve TC-004/039 and outstanding UI evidence.**

Review: Pham Dinh Tieu Long (pending). Original test dates are retained; 24/12/2026 retest dates follow the tester's reported run. PR number, fix commit SHA and merged main SHA are not supplied; record them after merge. Do not treat test-data correction or re-login as a product fix.

## 2. Bug Report

| Defect ID | Defect Title | Defect Description | Function ID | Severity | Reported By | Date Reported | Status | Comment |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| B001 | Negative cash balance rejected with 400 instead of 422 | TC-004: POST /wallets with CASH openingBalance -1000 returned 400 VALIDATION_ERROR. Spec Kit expects 422. No invalid wallet persisted. | UC-CLI-02 | Low (proposed) | Vuong Dac Gia Khiem | 24/12/2026 | Open — triage | Expected outcome (rejection) works; agree error contract with BE (Nhat). Retest TC-004 after resolution. Evidence TC-004-01..03.webp. No fix verified. |
| B002 | Spec XLSX export format rejected | TC-039: GET personal export format=EXCEL returned a valid .xlsx (200); format=XLSX returned 400 VALIDATION_ERROR. Spec Kit lists XLSX; OpenAPI lists EXCEL. | UC-DL-13 | Medium (proposed) | Vuong Dac Gia Khiem | 24/12/2026 | Open — triage | Align Spec Kit/OpenAPI/implementation with BE (Nhat). Retest both format values after agreement. Evidence TC-039-01..03.webp and TC-039-report.xlsx. No fix verified. |
| B003 | Backend-to-AI-service HTTP client compatibility | With Gemini configured, end-to-end analysis still fell back to BASIC. Backend HTTP client was updated to explicitly use HTTP/1.1; subsequent AI-service requests were logged as HTTP/1.1. The HTTP change alone did not resolve the provider schema failure. | UC-AI-01 | Medium (proposed) | Vuong Dac Gia Khiem | 24/12/2026 | Fix in PR — pending merge | HttpAiAdvisoryClient.java: set HttpClient.Version.HTTP_1_1. Rebuilt backend. Joint end-to-end retest succeeded after B004 fix; verify on merged main. |
| B004 | Gemini output fails strict AI response schema | Direct provider diagnostic returned ValidationError: budget_suggestions explanation missing, rationale extra, goal_assessments missing, and extra fields including schema_version. AI-service returned 503; backend fell back to BASIC. | UC-AI-01 | Medium (proposed) | Vuong Dac Gia Khiem | 24/12/2026 | Fix in PR — pending merge | AI-service provider response change applied; direct provider/schema diagnostic subsequently reported SUCCESS. TC-041E returned 200, source=AI on local fix branch. One earlier regenerate log showed 503 then 200; verify stability and fallback on merged main. |

Issue log: severity is proposed, not approved. B001/B002 remain open contract issues; B003/B004 remain open until merged and verified. The initial TC-041/048 environment blockers are retained as execution history, not counted as separate product defects.

## 3. Detailed Test Execution

Evidence filenames for the initial run are preserved from the original report; verify exact extensions and names before copying to PA/PA5/testcases. Retest evidence is identified by screenshot/log content because saved filenames were not supplied; insert actual filenames before submission. PASS with scope notes is not full UI coverage.

### UC-CLI-02 - Manage Personal Wallets

| Case ID | Use case ID | Test case | Tested date | Pass / Fail | Actual result | Evidence (file names) | Tester | Note / follow-up |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-001 | UC-CLI-02 | Create a cash wallet | 23/12/2026 | PASS | 201 Created / 200 OK. QA Cash (CASH, VND) was listed with matching ID; current and available balance 5,000,000; reserved 0. Postman 5/5. | TC-001-01.png<br>TC-001-02.png | Vuong Dac Gia Khiem |  |
| TC-002 | UC-CLI-02 | Create a bank wallet | 23/12/2026 | PASS | 201 Created / 200 OK. QA Bank (BANK, VND) persisted with opening/current/available balance 1,000,000. Postman 5/5. | TC-002-01.png<br>TC-002-02.png | Vuong Dac Gia Khiem |  |
| TC-003 | UC-CLI-02 | Create a credit card wallet | 23/12/2026 | PASS | 201 Created / 200 OK. QA Card (CREDIT_CARD, VND) persisted with zero balance. Postman 5/5. | TC-003-01.png<br>TC-003-02.png | Vuong Dac Gia Khiem |  |
| TC-004 | UC-CLI-02 | Reject a negative cash balance | 23/12/2026 | PENDING | 400 VALIDATION_ERROR: Only CREDIT_CARD wallets may have a negative opening balance. GET 200 before/after; wallet IDs/count unchanged and invalid wallet absent. Postman 7/7. | TC-004-01.png<br>TC-004-02.png<br>TC-004-03.png | Vuong Dac Gia Khiem | Business rejection works; Spec Kit expects 422 vs actual 400. B001; confirm contract with BE. |
| TC-005 | UC-CLI-02 | Allow a negative credit card balance | 23/12/2026 | PASS | 201 Created / 200 OK. Credit card QA Debt retained current balance -100,000 VND after reload. Postman 5/5. | TC-005-01.png<br>TC-005-02.png | Vuong Dac Gia Khiem |  |
| TC-006 | UC-CLI-02 | Reject a missing wallet name | 23/12/2026 | PASS | 400 VALIDATION_ERROR for missing name; before/after GET 200, wallet list unchanged. Mobile UI displayed Enter a wallet name (1-40 characters). Postman 5/5. | TC-006-01.png<br>TC-006-02.png<br>TC-006-03.png<br>TC-006-04.png | Vuong Dac Gia Khiem | API + mobile validation evidence. |
| TC-007 | UC-CLI-02 | Rename a wallet | 23/12/2026 | PASS | Create 201, PATCH 200, GET 200. Name changed to QA Renamed; original ID and balance 100,000 preserved and version increased. Postman 7/7. | TC-007-01.png<br>TC-007-02.png<br>TC-007-03.png | Vuong Dac Gia Khiem |  |
| TC-008 | UC-CLI-02 | Reject an old wallet version | 23/12/2026 | PASS | 409 WALLET_VERSION_CONFLICT for stale version; GET 200 confirmed original updated name, version and balance 100,000 remained unchanged. Postman 4/4. | TC-008-01.png<br>TC-008-02.png | Vuong Dac Gia Khiem |  |
| TC-009 | UC-CLI-02 | Archive and restore a wallet | 23/12/2026 | PASS | Create 201; archive and unarchive 200. Archived wallet hidden from active list and visible with includeArchived; restored wallet appears in active list, same ID and balance 100,000. | TC-009-01.png<br>TC-009-02.png<br>TC-009-03.png<br>TC-009-04.png<br>TC-009-05.png<br>TC-009-06.png | Vuong Dac Gia Khiem |  |
| TC-010 | UC-CLI-02 | Reject archive with reserved savings | 23/12/2026 | PASS | Wallet, goal and ALLOCATE contribution created (201). Archive rejected with 409 WALLET_HAS_SAVINGS_RESERVE. GET 200: active, balance 5,000,000, reserved 4,500,000, available 500,000. Postman 11/11. | TC-010-01.png<br>TC-010-02.png<br>TC-010-03.png<br>TC-010-04.png<br>TC-010-05.png | Vuong Dac Gia Khiem |  |

### UC-CLI-08 - View Budget Status

| Case ID | Use case ID | Test case | Tested date | Pass / Fail | Actual result | Evidence (file names) | Tester | Note / follow-up |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-011 | UC-CLI-08 | View an unused budget | 23/12/2026 | PASS | Create wallet/budget 201; GET 200. Unused Food budget: limit 1,000,000, spent 0, remaining 1,000,000, 0%, OK. Postman 8/8. | TC-011-01.png<br>TC-011-02.png<br>TC-011-03.png | Vuong Dac Gia Khiem |  |
| TC-012 | UC-CLI-08 | Spend below 80% | 23/12/2026 | PASS | Expense created 201; GET 200: spent 790,000, remaining 210,000, 79%, OK. Notifications list returned 200 with no budget threshold alert. | TC-012-01(1).png<br>TC-012-02(1).png<br>TC-012-03(1).png | Vuong Dac Gia Khiem | Retest evidence available. |
| TC-013 | UC-CLI-08 | Reach 80% | 23/12/2026 | PASS | Expense created 201; GET 200: spent 800,000, remaining 200,000, 80%, WARNING. Exactly one BUDGET_80 and no BUDGET_100 alert. Postman 10/10. | TC-013-01.png<br>TC-013-02.png<br>TC-013-03.png | Vuong Dac Gia Khiem |  |
| TC-014 | UC-CLI-08 | Reach 99% | 23/12/2026 | PASS | Expense created 201; GET 200: spent 990,000, remaining 10,000, 99%, WARNING. No duplicate BUDGET_80; no BUDGET_100. Postman 10/10. | TC-014-01.png<br>TC-014-02.png<br>TC-014-03.png | Vuong Dac Gia Khiem |  |
| TC-015 | UC-CLI-08 | Reach 100% | 23/12/2026 | PASS | Expense created 201; GET 200: spent 1,000,000, remaining 0, 100%, EXCEEDED. Exactly one BUDGET_100 notification. Postman 10/10. | TC-015-01.png<br>TC-015-02.png<br>TC-015-03.png | Vuong Dac Gia Khiem |  |
| TC-016 | UC-CLI-08 | Spend above 100% | 23/12/2026 | PASS | Expense created 201; GET 200: spent 1,100,000, usage 110%, EXCEEDED; over budget 100,000. Postman 7/7. | TC-016-01.png<br>TC-016-02.png | Vuong Dac Gia Khiem |  |
| TC-017 | UC-CLI-08 | Avoid duplicate budget alerts | 23/12/2026 | PASS | Expense created 201; GET 200: usage 111%, EXCEEDED. Two notification reads confirmed one BUDGET_80 and one BUDGET_100 for the budget. Postman 14/14. | TC-017-01.png<br>TC-017-02.png<br>TC-017-03.png<br>tc-017-04.png | Vuong Dac Gia Khiem |  |
| TC-018 | UC-CLI-08 | Exclude unrelated transactions | 23/12/2026 | PASS | Fixtures created with 201. GET budget and drilldown 200: only Food personal expense 100,000 counted (10%, OK); unrelated category and group movement excluded. Postman 21/21. | TC-018-01.png<br>TC-018-02.png<br>TC-018-03.png<br>TC-018-04.png<br>TC-018-05.png<br>TC-018-06.png<br>TC-018-07.png<br>TC-018-08.png<br>TC-018-09.png | Vuong Dac Gia Khiem |  |
| TC-019 | UC-CLI-08 | Exclude other months and deleted expenses | 23/12/2026 | PASS | Fixtures created (201), deletion 200. GET budget/drilldown 200: only valid December expense 30,000 counted (3%, OK); November and deleted expenses excluded. Postman 19/19. | TC-019-01.png<br>TC-019-02.png<br>TC-019-03.png<br>TC-019-04.png<br>TC-019-05.png<br>TC-019-06.png<br>TC-019-07.png<br>TC-019-08.png | Vuong Dac Gia Khiem |  |
| TC-020 | UC-CLI-08 | View an empty budget list | 23/12/2026 | PASS | GET /budgets 200 with empty list; mobile displayed No server budgets yet. Postman 2/2. | TC-020-01.png<br>TC-020-02.png | Vuong Dac Gia Khiem | API + mobile empty state. |

### UC-CLI-11 - Add and Split Group Expense

| Case ID | Use case ID | Test case | Tested date | Pass / Fail | Actual result | Evidence (file names) | Tester | Note / follow-up |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-021 | UC-CLI-11 | Split equally with no remainder | 23/12/2026 | PASS | Group and expense created (201), reload 200. Three equal shares of 30,000 VND; total 90,000. Saved split verified. | TC-021-01.png<br>TC-021-02.png<br>TC-021-03.png | Vuong Dac Gia Khiem |  |
| TC-022 | UC-CLI-11 | Split equally with remainder | 23/12/2026 | PASS | 201 Created / 200 OK. EQUAL remainder distributed as 33,334 / 33,333 / 33,333 VND; sum 100,000. Postman 8/8. | TC-022-01.png<br>TC-022-02.png | Vuong Dac Gia Khiem |  |
| TC-023 | UC-CLI-11 | Split by exact amounts | 23/12/2026 | PASS | 201 Created / 200 OK. EXACT shares 50,000 / 30,000 / 20,000 VND persisted; total 100,000. Postman 8/8. | TC-023-01.png<br>TC-023-02.png | Vuong Dac Gia Khiem |  |
| TC-024 | UC-CLI-11 | Split by percentage | 23/12/2026 | PASS | 201 Created / 200 OK. PERCENTAGE shares 33,330 / 33,330 / 33,340 VND persisted; total 100,000. Postman 8/8. | TC-024-01.png<br>TC-024-02.png | Vuong Dac Gia Khiem |  |
| TC-025 | UC-CLI-11 | Split by shares | 23/12/2026 | PASS | 201 Created / 200 OK. SHARES 1:2:3 produced 10,000 / 20,000 / 30,000 VND; total 60,000. Postman 8/8. | TC-025-01.png<br>TC-025-02.png | Vuong Dac Gia Khiem |  |
| TC-026 | UC-CLI-11 | Reject an incorrect exact total | 23/12/2026 | PASS | 400 VALIDATION_ERROR for incorrect EXACT total; GET 200 before/after confirmed expense count and existing IDs unchanged. Postman 7/7. | TC-026-01.png<br>TC-026-02.png<br>TC-026-03.png | Vuong Dac Gia Khiem |  |
| TC-027 | UC-CLI-11 | Reject percentages below 100% | 23/12/2026 | PASS | 400 VALIDATION_ERROR for percentages totaling 90%; GET 200 before/after confirmed expense count and existing IDs unchanged. Postman 7/7. | TC-027-01.png<br>TC-027-02.png<br>TC-027-03.png | Vuong Dac Gia Khiem |  |
| TC-028 | UC-CLI-11 | Reject a zero share | 23/12/2026 | PASS | 400 VALIDATION_ERROR for a zero share; GET 200 after request confirmed original expense count/IDs unchanged. | TC-028-01.png<br>TC-028-02.png<br>TC-028-03.png | Vuong Dac Gia Khiem |  |
| TC-029 | UC-CLI-11 | Repeat the same expense request | 23/12/2026 | PASS | Initial and replay requests returned 201; same expense ID and original splits reused. GET 200 confirmed exactly one new expense. | TC-029-01.png<br>TC-029-02.png<br>TC-029-03.png<br>TC-029-04.png | Vuong Dac Gia Khiem |  |
| TC-030 | UC-CLI-11 | Reject request ID reuse with changed data | 23/12/2026 | PASS | 409 IDEMPOTENCY_CONFLICT: requestId already used with different payload. GET 200 verified original amount 100,000 and splits unchanged; no extra expense. Postman 10/10. | TC-030-01.png<br>TC-030-02.png<br>TC-030-03.png | Vuong Dac Gia Khiem |  |

### UC-DL-13 - Generate Financial Reports

| Case ID | Use case ID | Test case | Tested date | Pass / Fail | Actual result | Evidence (file names) | Tester | Note / follow-up |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-031 | UC-DL-13 | Generate a personal cashflow report | 23/12/2026 | PASS | Income/expense created 201; cashflow GET 200: income 1,000,000, expense 300,000, net 700,000 VND, opening balance excluded. Cashflow assertions 5/5; PDF/XLSX totals independently match. | TC-031-01.png<br>TC-031-02.png<br>TC-031-03.png<br>TC-031-04.png | Vuong Dac Gia Khiem | TC-031A shows 201/2 of 2 but stale UNAUTHORIZED body. Recapture wallet GET if needed. |
| TC-032 | UC-DL-13 | Separate categories and currencies | 23/12/2026 | PASS | USD wallet and expense created 201. Multi-currency GET 200: VND Food 300,000 and USD Food 50; totals separate. Postman 9/9. | TC-032-01.png<br>TC-032-02.png<br>TC-032-03.png | Vuong Dac Gia Khiem |  |
| TC-033 | UC-DL-13 | Compare monthly spending | 23/12/2026 | PASS | November expense created 201. MoM report GET 200: previous expense 200,000; current 300,000; delta 100,000, growth 50%. Postman 7/7. | TC-033-01.png<br>TC-033-02.png | Vuong Dac Gia Khiem |  |
| TC-034 | UC-DL-13 | Handle a zero baseline | 23/12/2026 | PASS | GET 200: previous income 0; incomeGrowthPercent null; no divide-by-zero error. Postman 5/5. | TC-034-01.png | Vuong Dac Gia Khiem |  |
| TC-035 | UC-DL-13 | Filter dates and deleted expenses | 23/12/2026 | PASS | Expense created 201 and deleted 200. Single-day report 200: expense 300,000, income 0, net -300,000; one transaction. Deleted/out-of-range excluded. Postman 9/9. | TC-035-01.png<br>TC-035-02.png<br>TC-035-03.png | Vuong Dac Gia Khiem |  |
| TC-036 | UC-DL-13 | View a report with no transactions | 23/12/2026 | PASS | GET 200 for empty period; income, expense and net zero, no transactions, category breakdowns empty. Postman 6/6. | TC-036-01.png | Vuong Dac Gia Khiem | API empty result; no separate UI evidence. |
| TC-037 | UC-DL-13 | Reject a reversed date range | 23/12/2026 | PASS | 400 VALIDATION_ERROR for reversed date range; report not generated. Postman 2/2. | TC-037-01.png | Vuong Dac Gia Khiem |  |
| TC-038 | UC-DL-13 | Export a PDF report | 23/12/2026 | PASS | PDF export 200; file opened; December period, income 1,000,000, expense 300,000, net 700,000 VND and two transactions match the cashflow report. | TC-038-01.png<br>TC-038-02.png<br>TC-038-report.pdf | Vuong Dac Gia Khiem | Downloaded PDF verified. |
| TC-039 | UC-DL-13 | Export an Excel report | 23/12/2026 | FAIL | format=EXCEL returned 200 and valid .xlsx: Summary, Categories, Daily Cashflow, totals 1,000,000 / 300,000 / 700,000 VND. format=XLSX returned 400 VALIDATION_ERROR. | TC-039-01.png<br>TC-039-02.png<br>TC-039-03.png<br>TC-039-report.xlsx | Vuong Dac Gia Khiem | B002; Spec Kit expects XLSX; OpenAPI specifies EXCEL. Confirm contract; cannot mark full case PASS. |
| TC-040 | UC-DL-13 | Reject an outsider's group report | 23/12/2026 | PASS | Owner summary 200 with totalExpenses 550,000 VND and six expenses; outsider request rejected with 403 GROUP_ACCESS_DENIED. Postman 5/5. | TC-040-01(1).png<br>TC-040-02(1).png | Vuong Dac Gia Khiem | Retest after re-login. |

### UC-AI-01 - Generate AI Financial Analysis

| Case ID | Use case ID | Test case | Tested date | Pass / Fail | Actual result | Evidence (file names) | Tester | Note / follow-up |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-041 | UC-AI-01 | Generate an AI analysis | 24/12/2026 | PASS | Initial (23/12): BASIC, AI_READY, 15/16; live provider unavailable. Retest (24/12, local fix branch): POST /ai/analyses returned 200 in 4.08 s, source=AI, generationNumber=1, baselineMonthCount=1, income 5,000,000 VND and expense 1,500,000 VND; 6/6 assertions. TC-041F reported PASS by tester. | Initial: TC-041-01.png<br>TC-041-05.png<br>TC-041-06.png<br>TC-041B.png<br>TC-041C.png<br>TC-041D.png<br>Retest: TC-041E response screenshot; TC-041F result (tester report; filename pending). | Vuong Dac Gia Khiem | B003/B004. Real Gemini run verified locally, not mock. Record actual retest evidence filenames; verify after merge. |
| TC-042 | UC-AI-01 | Reject insufficient financial data | 23/12/2026 | PASS | New user without financial data: POST 422 INSUFFICIENT_FINANCIAL_DATA; GET 404 AI_ANALYSIS_NOT_FOUND; no analysis persisted. Postman 4/4. | TC-042-01.png<br>TC-042-02.png | Vuong Dac Gia Khiem |  |
| TC-043 | UC-AI-01 | Handle limited history | 23/12/2026 | PASS | API 200: limitedHistory=true, baselineMonthCount=0; BASIC analysis uses salary 5,000,000 and expense 1,500,000. Same analysis ID observed; generation reached 3 after repeated Send. | TC-043-01(1).png<br>TC-043-02(1).png<br>TC-043-03(1).png<br>TC-043-04(1).png<br>TC-043-05(1).png | Vuong Dac Gia Khiem | API pass only. Initial duplicate data corrected; generation assertion mismatch due to repeated Send; no UI confirmation/retest of E. |
| TC-044 | UC-AI-01 | Check spending anomaly | 23/12/2026 | PASS | December analysis 200 BASIC: November Food spend 3,000,000 vs budget 2,000,000 (150%, EXCEEDED); Sep/Oct mean 1,000,000; OVER_BUDGET anomaly. Postman 16/16. | TC-044-01.png<br>TC-044-02.png<br>TC-044-03.png<br>TC-044-04.png<br>TC-044-05.png<br>TC-044-06.png | Vuong Dac Gia Khiem |  |
| TC-045 | UC-AI-01 | Reuse a saved analysis | 23/12/2026 | PASS | Two cached requests 200 returned same analysis ID, generation 1, timestamp and source; no observable new generation. Postman 6/6. | TC-045-01.png<br>TC-045-02.png | Vuong Dac Gia Khiem | Internal quota counter not independently inspected. |
| TC-046 | UC-AI-01 | Regenerate an analysis | 24/12/2026 | PASS | Initial (23/12): regenerate 200, same ID, generation 2, later timestamp; GET 200, Postman 8/8. During diagnosis, repeated sends/stale expected ID caused assertion failures despite 200. Local fix-branch clean-fixture retest reported all PASS by tester after real-AI generation. | Initial: TC-046-01.png<br>TC-046-02.png<br>Retest: tester report; final A/B screenshot filenames pending. | Vuong Dac Gia Khiem | Keep original execution history. Do not classify a stale fixture assertion as a confirmed product bug. Re-run A/B on merged main with fresh baseline variables. |
| TC-047 | UC-AI-01 | Enforce daily AI limit | 23/12/2026 | PASS | Five generations returned 200 (1-5); sixth 429 AI_RATE_LIMIT_EXCEEDED. Cached request 200, generation 5. Postman 19/19. | TC-047-01.png<br>TC-047-02.png<br>TC-047-03.png<br>TC-047-04.png<br>TC-047-05.png<br>TC-047-06.png<br>TC-047-07.png<br>TC-047-08.png<br>TC-047-09.png | Vuong Dac Gia Khiem |  |
| TC-048 | UC-AI-01 | Remove private data from outbound AI input | 24/12/2026 | PENDING | Initial (23/12): BLOCKED; no outbound capture. Retest (24/12): isolated OpenAI-compatible mock provider returned source=AI, generation 1; HTTP 200, 6/6. Captured outbound requests: 1; sensitive data matches: 0 for the 12 supplied name, email, wallet/title and identifier-key patterns. The fixture had goals=[]; specific goal alias and all literal UUID checks were not demonstrated. | Retest: TC-041E mock response screenshot (78 ms); docker logs finsync-tc048-stub and PowerShell count output (1 request, 0 matches). Saved filenames pending. | Vuong Dac Gia Khiem | Capture no longer blocked. Tested privacy checks PASS, full TC-048 pending: verify synthetic goal, original IDs/notes and CAT_/GOAL_ alias payload; confirm approved capture and restoration. Mock output is not a real-Gemini test. |
| TC-049 | UC-AI-01 | Use BASIC when provider is unavailable | 23/12/2026 | PASS | Provider configured: False; generated BASIC analysis 200 with actual salary 5,000,000, Food expense 1,500,000 and suggested budget 1,500,000. Postman 5/5. | TC-049-01.png<br>TC-049-02.png | Vuong Dac Gia Khiem | API fallback verified; provider-503 log and mobile BASIC badge not captured. |
| TC-050 | UC-AI-01 | Keep budgets unchanged without confirmation | 23/12/2026 | PASS | Budget count 1 before/after; same budget ID, limit 2,000,000 and version 0. Analysis suggestion generated; application history empty and no December budget added. Postman 13/13. | TC-050-01.png<br>TC-050-02.png<br>TC-050-03.png<br>TC-050-04.png | Vuong Dac Gia Khiem | API-only evidence; UI open-without-confirm not exercised separately. |

### UC-ADM-03 - Lock and Unlock Account

| Case ID | Use case ID | Test case | Tested date | Pass / Fail | Actual result | Evidence (file names) | Tester | Note / follow-up |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-051 | UC-ADM-03 | Lock a user account | 23/12/2026 | PASS | New USER registered 201, ACTIVE. Admin Web lock with reason Policy breach succeeded; GET LOCKED with lockedAt and reason. USER_LOCK audit recorded ACTIVE to LOCKED. Postman 9/9. | TC-051-01.png<br>TC-051-02.png<br>TC-051-03.png<br>TC-051-04.png<br>TC-051-05.png | Vuong Dac Gia Khiem | API + Admin Web. |
| TC-052 | UC-ADM-03 | Reject a blank lock reason | 24/12/2026 | PASS | UI blocked missing reason with Please fill out this field. Whitespace API request 400 VALIDATION_ERROR (must not be blank). Target ACTIVE, lockedAt/lockReason null; audit total 0. Retest 10/10. | TC-052-01(1).png<br>TC-052-02(1).png<br>TC-052-03(1).png<br>TC-052-04(1).png<br>TC-052-05(1).png<br>TC-052-06(1).png | Vuong Dac Gia Khiem | Fresh retry user; prior historical audit entry was fixture contamination, not a product defect. |
| TC-053 | UC-ADM-03 | Cancel a lock action | 24/12/2026 | PASS | Entered QA cancellation test and selected Cancel. Dialog closed; UI stayed Active; DevTools lock filter showed no request. GET 200 confirmed ACTIVE and null lock fields; USER_LOCK audit empty. Postman 6/6. | TC-053-01.png<br>TC-053-02.png<br>TC-053-03.png<br>TC-053-04.png<br>TC-053-05.png | Vuong Dac Gia Khiem | API + Admin Web. |
| TC-054 | UC-ADM-03 | Prevent an administrator self-lock | 24/12/2026 | PASS | Admin Web own row displays Your account instead of Lock. Self-lock POST 409 CANNOT_LOCK_SELF; GET 200 admin role ADMIN, ACTIVE and null lock fields. | TC-054-01.png<br>TC-054-02.png<br>TC-054-03.png<br>TC-054-04.png | Vuong Dac Gia Khiem | TC-054A screenshot body UNAUTHORIZED contradicts displayed 200/2 of 2; recapture identity check. Core protection verified. |
| TC-055 | UC-ADM-03 | Reject lock by regular user | 24/12/2026 | PASS | Regular login and identity GET 200, caller USER distinct from target. Lock attempt 403 FORBIDDEN (Access denied). Target remained ACTIVE, lock fields null and USER_LOCK audit count 0 before/after. Postman 14/14. | TC-055-01.png<br>TC-055-02.png<br>TC-055-03.png<br>TC-055-04.png<br>TC-055-05.png<br>TC-055-06.png<br>TC-055-07.png | Vuong Dac Gia Khiem |  |
| TC-056 | UC-ADM-03 | Invalidate old access and refresh tokens | 24/12/2026 | PASS | User registered 201; login 200 issued tokens; old access GET /wallets 200 before lock. Admin lock 200, LOCKED; old access and refresh rejected; no new tokens. Measured access/refresh revocation 127/145 ms (<2 s). Postman 12/12. | TC-056-01.png<br>TC-056-02.png<br>TC-056-03.png<br>TC-056-04.png<br>TC-056-05.png | Vuong Dac Gia Khiem | Exact rejection status not shown in combined assertion screenshot; measured from start of lock test. |
| TC-057 | UC-ADM-03 | Reject locked-user login | 24/12/2026 | PASS | Locked-user login with correct credentials returned 403 ACCOUNT_LOCKED; no tokens issued. GET 200 before/after confirmed account stays LOCKED and lock metadata present. Postman 7/7. | TC-057-01.png<br>TC-057-02.png<br>TC-057-03.png | Vuong Dac Gia Khiem |  |
| TC-058 | UC-ADM-03 | Check the lock audit entry | 24/12/2026 | PASS | GET audit 200: one USER_LOCK entry; admin/target/reason correct; before ACTIVE, after LOCKED; recursive sensitive-key assertions passed. Postman 5/5. | TC-058-01.png | Vuong Dac Gia Khiem | Sensitive field names checked; not a comprehensive secret-leak audit. |
| TC-059 | UC-ADM-03 | Unlock user and allow login | 24/12/2026 | PASS | Unlock 200 with Verified owner; GET 200 persisted ACTIVE with null lock fields. Login 200 issued new tokens distinct from originals. USER_UNLOCK log shows LOCKED to ACTIVE. Postman 11/11. | TC-059-01.png<br>TC-059-02.png<br>TC-059-03.png<br>TC-059-04.png | Vuong Dac Gia Khiem |  |
| TC-060 | UC-ADM-03 | Reject an old refresh token after unlock | 24/12/2026 | PASS | Old refresh token returned 401 INVALID_REFRESH_TOKEN without new tokens. New access token GET /wallets 200 returned wallet data. Postman 6/6. | TC-060-01.png<br>TC-060-02.png | Vuong Dac Gia Khiem |  |
