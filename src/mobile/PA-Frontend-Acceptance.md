# FinSync frontend acceptance — PA1 through PA5

Baseline: Android and Admin Web at `feature/mobile-ui` commit `b028e87c`. This
checklist maps the team’s frontend deliverables to the assignment criteria and
records what still needs evidence. It can be used to reconcile the final PA5
test results with the Android and Admin Web handoffs.

## Assignment criteria

| Assignment | Source | Frontend acceptance |
| --- | --- | --- |
| PA1 | [Proposal and existing-app survey][pa1] | Check that the final app still serves the original personal and shared expense scenarios. Compare Quick Add, wallet/history navigation and the group balance flow with the team’s Money Lover and Splitwise survey. |
| PA2 | [Project plan and vision][pa2] | Confirm that the final build matches the agreed scope and release plan. Use the current app and screenshots to resolve differences with the vision and build descriptions. |
| PA3 | [Assignment][pa3], [client use cases][ucs] | Verify registration, login, profile updates, sign-out and error recovery with a real account. Use `UC-CLI-01`–`09` as acceptance criteria for the personal finance features delivered in PA5, including save feedback, draft retention, filtering and Undo. |
| PA4 | [Assignment PDF][pa4], [approved use-case changes][pa4changes] | Verify `UC-CLI-10`–`12` with PA5 backend data: groups and invitations, four split methods, rounding, simplified balances, full/partial settlement and a reload after saving. Check the Frontend C4 component diagram and runtime deployment against the source. |
| PA5 | [Assignment and grading rubric][pa5], [team assignment][pa5tasks] | Verify `PA5-13` Android, `PA5-14` Admin Web, `PA5-15` bug closure and `PA5-Demo-4`. The team report calls for at least 50 executed cases across at least five use cases, with ten cases per use case and AI coverage. Link failed cases to bug reports and retest results. |

## Verified in this pass

| Area | Result |
| --- | --- |
| Android build | Debug app and test APKs assembled. All 86 JVM tests passed. `lintDebug` reported no issues. |
| Android live regression | Pixel 7 passed all 13 focused tests with the isolated PA5 backend after updating the profile return test and adding save confirmation for server transactions. The run covered account/profile, group invitations and four split methods, partial payment, shared personal data across screens, budget thresholds, savings, basic export format checks, BASIC analysis and an unavailable ledger endpoint. |
| Admin Web | Production build passed. Both Edge tests passed against the isolated PA5 backend, including the Demo-4 lock/unlock and rate update rehearsal. |

These results cover focused frontend checks. The official PA5 case results and
Bug Report still need to be linked before the team closes acceptance.

## PA3 transaction and PA5 export follow-up

- `UC-CLI-05`–`07`: Pixel 7 retained the search and Expense filter after
  viewing, editing, deleting and restoring a PA5 transaction. The test covers
  keeping an unfinished edit and cancelling the delete confirmation. Backend
  checks confirm that Undo restores the same transaction ID and edited amount.
- `PA5-13`: Exported QA files through Android Files using the
  selected current month. The PDF and Excel files saved on Pixel 7 reconcile to
  the seeded expense of 24,680 VND. The PDF rendered in the Android PDF viewer.
  Excel was handed to Collabora Office. Before installing it, the same action
  displayed the missing-viewer message and kept the saved file.
- `UC-CLI-05`: Pixel 7 restored row 27 to the same screen position after
  opening its details and returning to a 34-transaction PA5 history.
- `UC-CLI-04` / `PA5-13`: The Pixel 7 form retained the 45,678 VND draft and
  notes after two connection interruptions. The first stopped the request
  before PA5 received it. The second discarded the response after PA5 created
  the record. The final retry returned the original ID, and the server ledger
  contained one transaction.

To rerun these two cases, start the dedicated PA5 QA backend on port `18086`,
build and install the debug/test APKs, then start the local proxy from
`src/mobile` with `python scripts/pa5_save_fault_proxy.py`. On Pixel 7 run:

```powershell
adb shell am instrument -w -e runPa5Unified true -e pa5SaveFaultProxy http://10.0.2.2:18096 -e class 'com.finsync.ui.UnifiedPa5LedgerTest#longServerHistoryRestoresScrollAfterOpeningDetails,com.finsync.ui.UnifiedPa5LedgerTest#saveRetryRetainsDraftAndDoesNotDuplicateAfterLostResponse' com.finsync.test/androidx.test.runner.AndroidJUnitRunner
```

## Android release verification

- `assembleRelease`, `bundleRelease`, and `lintRelease` passed on `08336b04`.
  The unsigned production APK has application ID `com.finsync`, minimum SDK
  API 26, and `debuggable=false`. The manifest excludes the local QA CA and
  debug network configuration.
- The separately signed `com.finsync.releaseqa` APK ran on Pixel 7 with the
  isolated PA5 backend over HTTPS and its local QA CA. A fresh account saw an
  empty wallet list and no Sample workspace entry. A 67,890 VND quick expense
  persisted once and appeared in Overview, Wallets, and Reports.
- Production signing and the final device run require the team's production
  HTTPS URL and release signing configuration.

## Remaining acceptance work

| Priority | Criterion | Evidence needed before closing |
| --- | --- | --- |
| P0 | Final demo journeys and production configuration | Run account/profile, the personal ledger, groups/debts, AI and Admin Web using the same approved backend version. Install the signed release against the team’s production HTTPS URL and verify the package from a clean install. The public mobile branch needs the separately provided PA5 backend and release credentials. |
| P0 | PA5-15 official QA closure | Reconcile verified frontend checks with the QA Lead’s case IDs and Bug Report. Record date, actual result, pass/fail and follow-up test for every fix. The official Bug Report was absent from the provided files and the refs inspected. |
| P1 | PA4 coverage and documentation | Complete any remaining invitation/settlement variants, and update screenshots plus the C4 diagram in the group’s final submission. Follow the approved PA4 scope for group corrections, deletions and refunds. |
| P1 | PA5 budgets, savings and exports | Add file-picker cancellation to the final QA record and link the existing Excel network interruption evidence to the official case IDs. |
| P1 | AI and features with unresolved acceptance | BASIC analysis and budget confirmation are currently supported. Verify Gemini output with the AI workstream. Reconcile receipt upload, offline sync, password recovery and custom categories with the actual backend contracts and the scope approved for submission. The inspected transaction attachment endpoint accepts file metadata and an existing `storageKey`; it does not by itself accept image bytes. |

Existing QA evidence: [PA4 Android acceptance](PA4_S4_10_ACCEPTANCE.md),
[PA4 backend integration](PA4_BACKEND_INTEGRATION.md),
[PA5 frontend handoff](../admin-web/PA5-FRONTEND-HANDOFF.md) and
[PA5 demo runbook](../admin-web/PA5-15-DEMO.md).

[pa1]: https://github.com/pdtLong2929/FinSync/blob/3e62e8c70ff24ffc4505604dbe3e39fd7b1cca95/PA/PA1/pa1_project_assignment_specification.md
[pa2]: https://github.com/pdtLong2929/FinSync/blob/3e62e8c70ff24ffc4505604dbe3e39fd7b1cca95/PA/PA2/pa2_project_assignment_specification.md
[pa3]: https://github.com/pdtLong2929/FinSync/blob/3e62e8c70ff24ffc4505604dbe3e39fd7b1cca95/PA/PA3/pa3_project_assignment_specification.md
[ucs]: https://github.com/pdtLong2929/FinSync/tree/3e62e8c70ff24ffc4505604dbe3e39fd7b1cca95/PA/PA3/use-cases
[pa4]: https://github.com/pdtLong2929/FinSync/blob/3e62e8c70ff24ffc4505604dbe3e39fd7b1cca95/PA/PA4/PA4-2026.pdf
[pa4changes]: https://github.com/pdtLong2929/FinSync/blob/3e62e8c70ff24ffc4505604dbe3e39fd7b1cca95/PA/PA4/Changes.md
[pa5]: https://github.com/pdtLong2929/FinSync/blob/df03cc626d0c103ad9893b7d82aab64a6646d486/PA/PA5/PA5-2026.md
[pa5tasks]: https://github.com/pdtLong2929/FinSync/blob/df03cc626d0c103ad9893b7d82aab64a6646d486/PA/PA5/PA5_Task_Assignment.md
