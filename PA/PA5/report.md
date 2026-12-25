# PA5-2026 Report — FinSync (Group 04)
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

**Course:** CS300 - CSC13002 - Introduction to Software Engineering

**Sprint 5 period:** TODO

**Build tested:** TODO

**Submission branch:** `documentation`

## Team contributions
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

| Member | Student ID | Responsibilities | Evidence |
| --- | --- | --- | --- |
| TODO | TODO | TODO | TODO |

## A. Functional testing
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

### A.1 Test plan
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

- Objectives, scope and exclusions — TODO
- Features and use cases under test — TODO
- Devices, software versions, tools and test data — TODO
- Schedule and responsibilities — TODO
- Entry criteria — TODO
- Exit criteria — TODO
- Full test plan — TODO

### A.2 Spec Kit test review
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

| PA3 or PA4 source | Original case | Issue or coverage gap | Revision and rationale | Final case ID |
| --- | --- | --- | --- | --- |
| TODO | TODO | TODO | TODO | TODO |

### A.3 Functional test cases
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

TODO — Cover at least five use cases with ten or more cases each. Include AI features with specific inputs and observable acceptance criteria.

| Case ID | Use case | Preconditions | Input | Steps | Expected result |
| --- | --- | --- | --- | --- | --- |
| TODO | TODO | TODO | TODO | TODO | TODO |

### A.4 Execution results
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

| Case ID | Date | Pass/Fail | Actual result | Evidence | Bug IDs for failures |
| --- | --- | --- | --- | --- | --- |
| TODO | TODO | TODO | TODO | TODO | TODO |

### A.5 Bug report
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

TODO — Link every failed case to at least one defect. Include defects fixed before the final run.

| Bug ID | Case ID | Description | Reproduction steps | Expected | Actual | Severity | Status | Retest |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TODO | TODO | TODO | TODO | TODO | TODO | TODO | TODO | TODO |

### A.6 Test summary
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

Features tested — TODO

| Feature | Total cases | Passed | Failed |
| --- | --- | --- | --- |
| TODO | TODO | TODO | TODO |
| **Total** | TODO | TODO | TODO |

Exit criteria assessment and remaining risks — TODO

## B. Final product demo
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

### B.1 Introduction (1–2 minutes)
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

- Problem statement — TODO
- Product positioning — TODO
- Target users — TODO

### B.2 Live walkthrough (10–12 minutes)
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

TODO — Map the main features to two or three end-to-end workflows. Assign a speaking part to every member.

| Workflow | Presenter | Use cases | Starting data | Actions | Expected outcome |
| --- | --- | --- | --- | --- | --- |
| TODO | TODO | TODO | TODO | TODO | TODO |

### B.3 Technical overview (2–3 minutes)
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Nguyen Le Duc Nhat (24120403) | Edited by: Ngo Thai Hoa (24120051)*

* **Technology stack (`main` `10a26af`):**
  * **Android Mobile Client (`src/mobile/`):** Kotlin `2.2.10`, AGP `9.4.1`, Gradle `9.6.0`, `compileSdk = 37` (`minSdk = 26`), Jetpack Compose BOM `2026.02.01`, Material 3, Retrofit `2.11.0` (`PersonalApi`) + `AccountHttp` (`HttpURLConnection`).
  * **Admin Web Portal (`src/admin-web/`):** React `19.2.0`, TypeScript `~5.9.3`, Vite `^7.3.0`, native `fetch` (`AdminApi`), custom semantic CSS, Playwright `^1.58.0` E2E tests.
  * **Backend Core API (`src/backend/`):** Java `21` LTS, Spring Boot `4.1.1`, Spring Security + Nimbus JOSE (`HS256` JWT) + `BCryptPasswordEncoder(12)`, Spring Data JPA (`ddl-auto=validate`), Spring Mail, Jackson 3, SpringDoc OpenAPI `3.0.2`.
  * **AI Microservice (`src/ai-service/`):** Python `3.12-slim` / FastAPI `0.2.0`, Uvicorn, Pydantic, `httpx`, internal token verification (`X-Internal-Token`), Google Gemini (`gemini-2.5-flash`) / OpenAI-compatible provider + deterministic `BASIC` fallback.
  * **Data, Caching & Orchestration (`docker-compose.yml`):** PostgreSQL `16-alpine` (Flyway `V1`–`V10`, **23 tables**), Redis `7-alpine` (AOF + `noeviction` for JWT `jti` denylist and atomic Lua AI daily rate limiter), and `init-secrets` (`alpine:3.21` generating `/run/finsync/*` secrets).
* **Architecture and C4 diagrams (PA4 $\rightarrow$ PA5 Synchronized):**
  * Full delta cataloged in [PA5 Changes.md](Changes.md), synchronized across [PA4 Tech Stack Specification](../PA4/tech-stack-specification.md), [PA4 C4 Level 1 System Context](../PA4/c4-level1-system-context.md), and [PA4 Report Parts B–D](../PA4/report.md).
  * Updated Mermaid diagram sources in [screenshots/c4/](screenshots/c4/c4-level1-system-context.mmd): Level 1 System Context, Level 2 Containers (**7** logical containers/clients), Level 3 Backend (**17** REST controllers, **17** service interfaces / **32** `service.impl` classes, **23** repositories), Level 3 Mobile (`ServerPersonal`, `ServerReportEntry`, `AiAdvisorScreen`, `ServerGroups`, `bank/` removed), Level 3 Admin Web (`App`, `Overview`, `Users`, `Categories`, `ExchangeRates`), and Deployment Topology (`backend:8080`, `ai-service:8001`, internal `postgres:5432` & `redis:6379`).
* **Spec Kit workflow and example:**
  * Developed iteratively using three Spec Kit feature packages: [specs/001-finsync-core-system/](../../specs/001-finsync-core-system/spec.md) (PA3 Build 1 Account & Session baseline), [specs/002-group-expense-debt-simplification/](../../specs/002-group-expense-debt-simplification/spec.md) (PA4 Build 2 Group Splits & Two-Heap Debt Simplification), and [specs/003-personal-finance-admin-ai/](../../specs/003-personal-finance-admin-ai/spec.md) (PA5 Build 3 Personal Wallets/Txns/7s Undo, Budgets & §4.5 Savings Guardrails, Notifications/Debt Reminders, PDF/XLSX Export, Admin RBAC/Audit/`V10` Exchange Rates, and PII-Stripped AI Advisor).
  * Concrete example (`specs/003`): specifying `BR-AI-03` (`CAT_*`/`GOAL_*` anonymization), 2-phase DB locking (`Phase 1 readOnly -> Redis Lua quota -> HttpAiAdvisoryClient :8001 -> Phase 2 ai_analyses`), and Hibernate 7 JSON `@Version` stability directly prevented concurrency deadlocks, PII leakage, and stale version conflicts during live integration (`64/64` Maven tests passing against PostgreSQL 16 + Redis 7).

## C. Reflective report
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

### C.1 Teamwork
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

TODO — Describe a success, a challenge and how the team responded.

### C.2 Spec Kit
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

TODO — Compare specification-driven development with the team's previous approach using concrete examples.

### C.3 AI tools
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

TODO — Explain how the team used AI, verified its output and handled limitations.

### C.4 SDLC feedback
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

TODO — Recommend specific changes to the course development process and explain their expected benefits.

### C.5 Individual reflections
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

TODO — Each member writes 3–5 sentences about their contributions and lessons learned.

| Member | Reflection |
| --- | --- |
| Pham Dinh Tieu Long | TODO |
| Ngo Thai Hoa | TODO |
| Nguyen Le Duc Nhat | TODO |
| Nguyen Phu Dat | TODO |
| Vuong Dac Gia Khiem | TODO |

## D. Final submission checklist
> *Performed by: TODO | Reviewed by: TODO | Edited by: TODO*

- [ ] TODO — Review PA1–PA5 for consistency and include English Markdown sources and PDFs.
- [ ] TODO — Verify authorship, review and editing credits for each section.
- [ ] TODO — Include the test plan, reviewed cases, execution records and bug report.
- [ ] TODO — Include the project-wide AI usage report and Git history.
- [ ] TODO — Include Spec Kit specifications, plans, tasks and generated tests.
- [ ] TODO — Include complete source without dependencies, virtual environments or build artifacts.
- [ ] TODO — Verify the contents of `PA5-Group04.zip`.
