# Implementation Plan: FinSync Client Finance

**Branch**: `002-client-finance` | **Date**: 2026-11-09 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification for the authenticated FinSync user client, based on the client and Data & Logic use cases, prototypes, README, and database design v1.0.

## Summary

Deliver the regular-user finance experience as a native Android application backed by versioned Spring Boot REST APIs. The client covers personal wallets and transactions, transfers, budgets and reports, groups and settlements, savings goals, notifications, and AI advice. The backend remains the authority for access control, financial validation, idempotency, atomic writes, balances, and database time-zone rules. User-requested and scheduled monthly AI analysis go through the backend to the isolated FastAPI service; the mobile client never connects directly to the database or AI provider. Additive Flyway migrations preserve the existing wallet and transaction records while adding category metadata and private receipt references. The Android client links a group movement only after the user selects an eligible source exposed by the authorized group APIs.

The Android and backend projects are scaffolded under the documented source paths. Existing build outputs are not treated as source or validation evidence.

## Technical Context

**Language/Version**: Kotlin for Android; Java 21 for the backend; Python 3.10+ for the isolated AI service. Compatible toolchain and dependency versions are recorded in the project build manifests.

**Primary Dependencies**: Jetpack Compose, Kotlin Coroutines, Retrofit; Spring Boot 3, Spring Security/JWT, Spring Data JPA/Hibernate, Flyway, SpringDoc OpenAPI; FastAPI for internal AI processing.

**Storage**: PostgreSQL 16 through the backend; receipt bytes are stored on a private backend filesystem path, mounted as the persistent `backend_receipts` Docker volume for local Compose runs. No durable offline ledger or local database is introduced in v1.0.

**Testing**: Android unit, Compose UI, and accessibility tests; backend unit, MVC/API, and PostgreSQL integration tests with migrations applied; FastAPI input/output, privacy-filter, and provider-fallback tests; contract validation for both APIs. Test frameworks and compatible versions are pinned during project scaffolding.

**Target Platform**: Native Android client under `src/mobile/android`; Spring Boot REST API; internal Python AI service. The client includes email/password registration and login with Android Keystore-backed token storage; broader account management remains separately scoped.

**Project Type**: Mobile client + REST API + internal AI service.

**Performance Goals**: At least 95% of overview/list reads display a result within 2 seconds and financial saves display a confirmed result within 3 seconds, measured end-to-end as defined by SC-009.

**Constraints**: WCAG 2.2 AA for primary client flows; account time zone for calendar behavior; exact VND/USD rules; no cross-currency totals or automatic money movement; paginated access to retained transaction history without a product-level count cap; idempotent financial retries; no confirmed transaction loss; no durable offline sync; AI receives only necessary de-identified aggregates.

**Scale/Scope**: Nine user stories and 40 functional requirements in the feature spec. Support long-lived transaction history through bounded cursor pages; no maximum per-user transaction count is imposed. No throughput or concurrent-user target is defined by the spec.

## Constitution Check

| Gate | Result | Evidence |
|---|---|---|
| Mobile architecture | PASS | Native Android uses Kotlin, Jetpack Compose, Coroutines, and Retrofit as required by Principle II. |
| Backend architecture | PASS | Financial rules and persistence use the Spring Boot 3 / Java 21 REST layered architecture, Spring Security/JWT, Flyway, and SpringDoc required by Principle III. |
| AI isolation | PASS | The client calls the backend only; AI processing remains in the Python/FastAPI service required by Principle IV. |
| Persistence | PASS | PostgreSQL 16 and JPA/Hibernate remain authoritative; additive Flyway migrations preserve existing wallet/transaction records and store receipt metadata separately from file bytes. |
| Non-custodial behavior | PASS | FinSync records externally completed settlements and does not collect bank credentials, hold funds, or initiate transfers. |
| Privacy and secrets | PASS | AI payloads exclude direct identity and user-entered names/notes/receipts; credentials stay in environment configuration and are never committed. |
| Quality gates | PASS | OpenAPI contracts, automated tests, migration checks, and container build validation are part of delivery. |

No constitution violations require an exception.

## Project Structure

### Documentation (this feature)

```text
specs/002-client-finance/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
└── contracts/
    ├── client-finance.openapi.yaml
    └── ai-service.openapi.yaml
```

### Source Code (planned paths)

```text
src/
├── mobile/
│   └── android/
│       └── app/src/
│           ├── main/java/com/finsync/mobile/
│           │   ├── data/{remote,repository}
│           │   ├── domain/{model,usecase}
│           │   └── ui/{navigation,overview,wallets,transactions,budgets,reports,groups,goals,analysis,notifications,components}
│           ├── test/java/com/finsync/mobile/
│           └── androidTest/java/com/finsync/mobile/
├── backend/
│   └── src/
│       ├── main/java/com/finsync/
│       │   ├── finance/{controller,service,repository,entity,dto}
│       │   ├── groups/{controller,service,repository,entity,dto}
│       │   └── analysis/{controller,service,client,dto}
│       ├── main/resources/db/migration/
│       └── test/java/com/finsync/
└── ai-service/
    ├── app/
    └── tests/
```

**Structure Decision**: Follow the repository's documented `src/mobile`, `src/backend`, and `src/ai-service` boundaries. The native Android path is selected for this plan because it is the client path present in the worktree and the Constitution defines its required stack. The Flutter alternative is not implemented by this feature branch. Feature UI state remains in screen-scoped ViewModels; HTTP and persistence access stay behind repositories; server-side business rules stay in Spring services. The Android and backend source/build files are present. Feature areas outside the implemented wallet and personal-transaction flows remain planned work; group movements use the authorized group-source APIs and remain server-validated.

## Design Gates

### Before Phase 0

- Constitution check passes.
- Feature specification has no unresolved `[NEEDS CLARIFICATION]` markers.
- Database design v1.0 and the clarified feature specification agree on timezone, data ownership, currency, ledger, and append-only rules.

### After Phase 1

- Client-facing REST operations are described in OpenAPI and exposed through SpringDoc.
- Entity mapping and additive Flyway migrations preserve existing wallet/transaction records; receipt metadata is added in its own table and file bytes stay outside PostgreSQL.
- The client cannot bypass backend authorization, version checks, or idempotency.
- The Android application contains no direct database or AI-provider connection.
- Quickstart scenarios cover the primary financial paths, failure behavior, and accessibility checks.

## Complexity Tracking

No constitution deviations or additional projects are introduced.
