# FinSync Android Frontend

## PA5 Mobile and Spring Boot on final-production

Run `docker compose up -d --build` from the repository root. Spring Boot applies
Flyway V11 automatically. Check `http://127.0.0.1:8080/actuator/health` before
signing in. Open `src/mobile` in Android Studio, use a full JDK 25 with jlink and
SDK 37, and run the debug build. The emulator uses `http://10.0.2.2:8080`.
Allow local network access when Android requests it. For USB testing use
`adb reverse tcp:8080 tcp:8080` and build with
`-Pfinsync.authBaseUrl=http://127.0.0.1:8080`. Supply an HTTPS base URL for release.
The client adds `/api/v1` itself.

Use a signed-in account for server data. Sample workspaces and the debug-only
device ledger remain separate. Photos, birthdays and bios stay on the device.
The online group ledger preserves recorded expenses and settlements.

- Profile includes notifications, reference currency conversion, password change
  and session management. Set the SMTP variables from the root `.env.example`
  for email recovery. Without SMTP the backend issues no outgoing email.
- Use Friends & invitations to request a connection with another registered email.
  Group owners can invite an account from Members. Recipients refresh Invitations
  to respond in the app within 24 hours. The existing single-use token flow remains
  available. Group expense reminders appear under the recipient's Notifications.
- Reports → AI Financial Advisor reviews the month before the selected budget
  month. To analyze this month's activity, choose next month. The app shows the
  source and asks for confirmation before applying a suggested budget.

### AI configuration

Compose starts FastAPI on port 8001 and routes requests through Spring Boot.
Android calls only the backend. Keep the provider key outside the app and Git.
To enable Gemini, set `GEMINI_API_KEY` in the root `.env` and optionally set
`GEMINI_MODEL`. Recreate the service with `docker compose up -d --build --wait`.
The default internal URL is `http://ai-service:8001`. Compose generates the
internal token automatically. FastAPI receives a separate read-only token volume.

Without a provider or when it fails validation, the backend returns BASIC.
The first analysis for a budget month is cached. Use **Refresh analysis** to
regenerate after adding credentials or changing transactions. Regeneration
consumes one daily request. The API uses `POST /api/v1/ai/analyses` and
`POST /api/v1/ai/analyses/{id}/apply`.

### Authenticated people endpoints

| Method | Path | Behaviour |
| --- | --- | --- |
| GET | `/api/v1/people` | Current user's pending requests and accepted friendships |
| POST | `/api/v1/people` | Send a friend request with `email`. Add `groupId` to invite a member as group owner |
| POST | `/api/v1/people/{id}/accept` | Recipient accepts the request |
| DELETE | `/api/v1/people/{id}` | Cancel, decline or remove a friendship without removing group membership |

### Local integration test

Run only with a disposable Spring Boot database and Redis instance. The live
test creates two accounts, wallets, financial entries and a group. It also sends
in-app notifications. From `src/mobile` run
`FINSYNC_TEST_PORT=8080 bash gradlew :app:testDebugUnitTest --rerun-tasks`.
For a controlled test provider, also set `FINSYNC_TEST_AI_SOURCE=AI` to verify
regeneration and apply a suggestion when present. Use `BASIC` for fallback.
Without the port variable the live case is skipped. The JVM test uses loopback,
independently of the emulator API address.

## Historical PA4 notes

The following notes describe earlier snapshots. The PA5 section above takes
precedence for account recovery, finance data and friends.


**2026-11-25 PA4 live integration:** signed-in Groups now offers **Server groups**
and **On this device** separately. Groups, guest members, four expense split modes,
balances, payment records and invitation-token joins use the new PA4 backend.
Local data remains unchanged. Online corrections/deletions and friend delivery
are not supported by this adapter. See [PA4_BACKEND_INTEGRATION.md](PA4_BACKEND_INTEGRATION.md)
for runtime, endpoint coverage, verification and exact limitations. Earlier
local-only Groups statements below describe On this device mode.

> Performed by: Nguyễn Phú Đạt (24120038). Team review pending.

Updated **2026-11-23**. Kotlin, Jetpack Compose, Material3 and the approved bright
Liquid Metal design. Application ID: `com.finsync`.

**Friends and invitations frontend:** Groups → Friends & invitations / Join with
code; group → Members → Invite members (email, accepted friends or local code).
Requests persist as **unsent device drafts** until a social backend is supplied.
No fictional friendships are preloaded, and saving a code does not join a group.
Profile is available from Overview's top-right avatar, with Edit profile,
Friends & invitations and a confirmed Log out action. See
[People frontend handoff](PEOPLE_FRONTEND_HANDOFF.md) for behavior, integration
boundaries.

**User account management now uses the demo backend and PostgreSQL/Redis:** real
registration, login, profile read/update, refresh and server logout. Financial
Groups now use a durable device ledger, scoped to the signed-in account or the
device workspace. A new workspace starts empty. Personal finance screens still
use fictional in-memory data. Group sync, online invitations and finance APIs
are pending backend integration.

### Groups and debts on this device

Open **Explore FinSync → Open sample workspace → Groups**, or open Groups after
sign-in. Each group has **Expenses / Balances / Members** sections. Create a group,
add member names, add an expense and review its split. Equal, Exact, Percentage and
Shares use whole-VND allocation. Tap an expense to see its original allocation,
edit its prefilled details or confirm removal; the snackbar offers **Undo**.

In **Balances**, use **Record payment** and choose **Full amount** or **Partial
payment**, then review and confirm the external payment record. Tap a confirmed
history row to correct its amount/date or remove an incorrect record with Undo.
These actions only update the shared ledger, never move/refund money or alter a
personal wallet. Existing payments are retained when an expense changes. Edit the
group's name/type/description from its details header. The debt explanation is
available on demand; optimized repayment paths preserve every member's net balance.

Groups, members, expenses and settlement history survive app restarts through an
atomic private file. Save errors retain the previous ledger and the form draft.
Signing in with another account opens that account's own ledger. Device workspace
data remains available when returning to exploration. Online invitations display
their unavailable state until group sync is integrated. Preview/test fixtures
remain separate from the normal app's empty-first-launch ledger.

## Start here

- [Account integration and backend/database setup](USER_ACCOUNT_INTEGRATION.md).
- [Frontend technical guide](FRONTEND_GUIDE.md): build/run, emulator, code structure,
  libraries, financial rules and remaining integration gaps.
- [Verification/status](FRONTEND_STATUS.md): exact results, scope and limitations.

## Build and run

Use PowerShell in `src/mobile`, or open this directory in Android Studio. Use the
bundled JDK, SDK matching compile SDK37, and the checked-in Gradle Wrapper.

```powershell
Set-Location 'C:\Users\namda\FinSync\src\mobile'
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug --console=plain
```

Default debug API is **`http://10.0.2.2:8080`**, matching the team's Docker backend
and prepared workstation script. Android Studio **Sync Now → Run (debug)** uses
this URL automatically; no Gradle property is required for the normal demo.
After pulling updates, rebuild/install the app; an old APK does not update with Git.
On Android 17 / API37, the debug app asks for Nearby devices / local network
permission when signing in or registering against `10.0.2.2`. Allow it to reach
the host's Docker API. If denied, use **Open app permissions**, allow access and
submit again. This permission is declared only in the debug manifest; public
HTTPS release deployments do not request it.
Only if the backend publishes a different port, override it explicitly, for example:

```powershell
.\gradlew.bat :app:assembleDebug '-Pfinsync.authBaseUrl=http://10.0.2.2:8081' --console=plain
```

Release has no default API URL and requires HTTPS when configured. Debug HTTP is
limited to `10.0.2.2`, `127.0.0.1`, `localhost`; no TLS validation is bypassed.
An existing `finsync.authBaseUrl` in project/user Gradle properties or a command-line
`-P` still overrides the default; remove a stale override to use port8080.
See the integration guide for the team's Docker/DB setup. On this already prepared
workstation, start/stop the private API/Redis runtime with:

```powershell
.\scripts\Start-LocalAuthBackend.ps1
# When finished; preserves database files and Redis AOF:
.\scripts\Stop-LocalAuthBackend.ps1
```

The scripts require the prepared private runtime and built backend JAR, not included
in Git. No credentials or binaries are bundled. The legacy database is retained;
new demo users belong to `finsync_userdemo`, not the old `finsync_authdev` database.

Start/reuse Pixel_7_2 following the guide; Android Studio need not stay open. After
ADB reports `device` and `sys.boot_completed=1`:

```powershell
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
& $adb devices -l
$deviceSerial = 'emulator-5554' # Use the actual device serial.
& $adb -s $deviceSerial install -r 'app\build\outputs\apk\debug\app-debug.apk'
& $adb -s $deviceSerial shell am start -n com.finsync/.MainActivity
```

## Account and profile

1. **Sign up**: display name, email, password/confirmation. Backend creates the user;
   Android shows **Account created**, then asks you to sign in.
2. **Get started → Sign in**: authenticated identity is loaded from `/users/me`;
   successful login opens Overview.
3. **Overview → top-right avatar → My profile → Edit profile**: save name/phone to
   the server. A version conflict preserves the draft and offers a confirmed reload.
4. Photo, birthday and bio are labeled **device-only** until their APIs exist.
   Photo Picker needs no broad media permission. Registered email is read-only.
5. **Sign out of account → Sign out**: server revokes the current session, then
   Android clears it. Temporary server errors are shown without false success.

Access/refresh credentials stay in memory. The client refreshes expired access,
serializes rotation, retries an unauthorized protected request at most once and
requires login for an invalid/locked session. App restart requires sign-in; there
is no remembered-login promise. Password recovery UI never claims email delivery
because this API is still absent. Financial data remains a separate sample workspace.

## Preserved local financial features

Wallet CRUD/archive/restore/transfers; income/expense forms, categories, validation,
history/search/filters, edit/delete/Undo; groups/members, Equal/Exact/Percentage/Shares
and external-settlement records; interactive reports, budgets and manually tracked
savings goals. The spending guide contains authored general advice, not AI output.

## Checks

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug --console=plain
# Booted emulator required. Live API tests are opt-in; see the integration guide.
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
```

See the status report for current results and separate historical runs. Native app
captures, APKs, private runtime state and logs are retained locally, excluded from
source delivery. Figma/prototype images are not evidence of backend integration.
