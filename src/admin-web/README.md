# FinSync Admin Web — PA5-14

React and TypeScript portal for administrators. Includes user search/status
filters and pagination, session-revoking account lock, unlock, default category
create/edit/archive/restore, VND/USD exchange rates with history, and operational
statistics.

## Docker Compose

From the repository root, set `FINSYNC_BOOTSTRAP_ADMIN_EMAIL` and
`FINSYNC_BOOTSTRAP_ADMIN_PASSWORD` in the local `.env` before starting the
backend. Use a new email. Existing accounts keep their role and password.
Run `docker compose up -d --build --wait`, then open http://127.0.0.1:5173.
Nginx serves the compiled React app and proxies requests to `backend:8080`
over the Compose network. Leave port 5173 free and stop any Vite instance first.
Only the build stage needs Node. Credentials are supplied to the backend only.

For a disposable Compose project only, set `FINSYNC_TEST_DOCKER=true` with
the QA credentials described below. Playwright then uses the existing server
on 127.0.0.1:5173 and skips the local Vite server. These tests change data.

## Local development

Use Node 22.12+ and an instance of the PA5 Spring Boot backend. Configure an
administrator using the backend's `FINSYNC_BOOTSTRAP_ADMIN_EMAIL` and
`FINSYNC_BOOTSTRAP_ADMIN_PASSWORD` environment variables before its first boot
with that account. Keep those values out of frontend configuration and Git.

From this directory in PowerShell:

```powershell
npm ci
$env:FINSYNC_API_PROXY = 'http://127.0.0.1:18086'
npm run dev
```

Open http://127.0.0.1:5173. Adjust the proxy target for your backend.
The default is http://127.0.0.1:8080. Set it through the shell environment.

## Release

Run `npm run build` and deploy only `dist/` over HTTPS. Route the site's
`/api/v1` requests to the production PA5 backend through a same-origin reverse
proxy. Keep the production database separate from QA. Test accounts, fixture
data, and demo seed scripts belong to the QA environment. The frontend build
does not import them, copy a public directory, or expose shell/.env variables
to browser code.

API routes come from PA5 backend reference `df03cc62`. Login uses
`clientType=ADMIN_WEB`. The UI checks the profile's administrator role and
the server enforces access to every admin endpoint. Access and refresh
tokens live in memory. Reloading the browser requires signing in again.

## Browser integration test

Use an isolated QA database. The test registers a test user and changes
categories and exchange rates, leaving audit and exchange-rate history.
Provide `FINSYNC_QA_ADMIN_EMAIL`, `FINSYNC_QA_ADMIN_PASSWORD`, and the
desired `FINSYNC_API_PROXY` via your shell environment. With Edge installed,
run `npm run test:e2e`. The test configuration requires an explicit localhost
QA endpoint when credentials are provided. To exercise the release assets,
run `npm run build`, set `FINSYNC_TEST_DIST=true`, then run the same tests.
This uses a local preview proxy and the built `dist/` files. Store any generated
QA login files with a `.private.json` suffix. Test output and screenshots are
in the ignored `test-results/` directory.
