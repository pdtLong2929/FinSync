# PA5-15 frontend rehearsal

Backend reference: PA5 `df03cc62`, running on localhost port 18086 with the
isolated PostgreSQL database `finsync_pa5_admin_qa`. Android debug APK uses
`-Pfinsync.authBaseUrl=http://10.0.2.2:18086`. Admin Web uses
`FINSYNC_API_PROXY=http://127.0.0.1:18086` at http://127.0.0.1:5173.

## Credentials and data

The ignored runtime directory is `src/mobile/.gradle/pa5-runtime/`.
`pa5-demo.private.json` contains the host and disposable lock-target logins.
`admin-qa.private.json` contains the QA admin login. Keep both files out of
the submission, screenshots and shared logs.

The host owns **Da Nang Weekend**, a VND group with guests **Linh** and
**Minh**. The baseline has **Seafood dinner (300,001 ₫)** paid by the host and
**Breakfast and coffee (90,000 ₫)** paid by Linh. Both use equal splits.
The server's baseline simplified transfers are **Minh → An, 130,000 ₫** and
**Linh → An, 40,000 ₫**. Rehearsal tests use separate generated accounts.

To create a fresh baseline for another rehearsal, export the credentials for
the isolated backend as `FINSYNC_QA_ADMIN_EMAIL` and
`FINSYNC_QA_ADMIN_PASSWORD`, then run `seed-pa5-demo.ps1 -CredentialFile <new-private-path>`
with PowerShell 7. The script creates an independent group and target account.

## Live demo (about 3 minutes 30 seconds)

| Elapsed | Cue | Duration |
|---|---|---|
| 0:00–0:20 | Open Da Nang Weekend and show people and source expenses. | 20 s |
| 0:20–1:10 | Show the odd split, enter Taxi to the hotel and verify the three shares before saving. | 50 s |
| 1:10–1:55 | Show the simplified transfers, record 10,000 ₫ and show the remaining debt. | 45 s |
| 1:55–2:40 | Switch to Admin Web, find the disposable user, lock and then unlock. | 45 s |
| 2:40–3:20 | Update USD → VND to 24,700 and show current rate and history. | 40 s |
| 3:20–3:30 | Recap and transition to the next speaker. | 10 s |

1. Sign in on Android with the host account. Open **Groups → Server groups → Da Nang Weekend**.
2. Show the existing 300,001 ₫ expense to explain the odd-dong split. Add
   **Taxi to the hotel**, 60,001 ₫, paid by the host and split equally between
   all three people. Use **Review split** before saving and check that the
   shares sum to the original amount.
3. Open **Balances** and show the simplified repayment plan. Pick a debt and
   use **Record payment → Partial payment**, with 10,000 ₫. Review and confirm.
   Show the reduced debt and the payment record. This records a payment made
   elsewhere and does not send money.
4. In Admin Web, open **Users**, search the exact disposable target email
   from the credential file, and lock it with reason “PA5 demo”. Show its
   status, then unlock it. Keep the host account signed in.
5. Open **Exchange rates**. Edit **USD → VND**, use **24,700 VND per USD**
   with source “PA5 live demo”, and show the current rate and history.

## Frontend review

The official PA5 Bug Report was not found in the supplied files, working tree or
visible QA references. Findings below come from this rehearsal and should be
cross-checked against Khiêm's report when it is available.

| Finding | Fix and verification |
|---|---|
| Exchange rate form allowed zero or more than six decimal digits to reach server-side validation. | Client validates a positive rate with the same precision limits. Browser test checks zero and excess precision, then saves and edits a valid rate against PA5. |

## Rehearsal results

- Android debug APK and test APK built. The 98 JVM tests passed.
- Pixel 7, live PA5 backend: 2/2 server group instrumented tests passed.
  Coverage includes native expense and partial payment, fresh server reload,
  invitations, four split modes, safe replay and cross-account access checks.
- Admin Web production build and Edge/Playwright scenario passed against the
  same QA database. Tests exercised account lock/unlock, session revocation,
  categories, exchange rates and telemetry.
- Seed verified that both expenses conserve whole VND and server balances sum
  to zero. Rehearsal accounts did not change the prepared demo group's debts.

### Timed PA5-Demo-4 run

- Pixel 7 native Compose and live PA5 passed. Taxi 60,001 ₫ produced shares
  20,000 / 20,000 / 20,001 ₫. The server returned debts of 150,000 and
  60,000 ₫. After a 10,000 ₫ partial payment, a fresh server read confirmed
  the payment and 200,000 ₫ outstanding in total.
- Edge and the same PA5 backend passed. The disposable user could not sign in
  while locked and could sign in after unlock. USD → VND became 24,700
  and was present in history. The previous current rate value and source
  were restored after the test. QA rate history retains the rehearsal entries.
- Automated action segments took approximately 16.5 s on Pixel 7 and
  2.3 s in Edge, excluding setup/cleanup and spoken presentation. The table
  gives the planned narration and transition budget, not a measured human run.
- Opt-in tests: Android `ServerGroupIntegrationTest#pa5Demo4Rehearsal`
  with `-e runPa5Demo4 true`; Playwright `tests/demo4-rehearsal.spec.ts`
  with `FINSYNC_RUN_DEMO4=true`. Always use the dedicated QA backend.
