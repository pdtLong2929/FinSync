# Research: FinSync Client Finance

**Date**: 2026-11-09
**Branch**: `002-client-finance`
**Inputs**: [spec.md](spec.md), [Constitution](../../.specify/memory/constitution.md), and database design v1.0.

## Context and Repository Baseline

- The product baseline is native Android with Kotlin, Jetpack Compose, Coroutines, and Retrofit; the repository also documents Flutter as an alternative. This feature selects Android because `src/mobile/android` is the available client path and the Constitution defines the native Android stack. Flutter is not part of this feature branch.
- The Android and backend source/build projects are now present under the documented paths. Existing build outputs are not treated as source or validation evidence.
- Database design v1.0 defines 22 PostgreSQL tables and the business invariants used below. This feature must map to that design rather than inventing a second ledger or storing derived balances.
- Full account management remains a separate capability. This implementation adds only the email/password registration and login needed by the mobile client; protected API ownership is derived from the verified JWT subject.

## Decisions

### D1. Native Android client

**Decision**: Implement this feature in Kotlin with Jetpack Compose, screen-scoped ViewModels, Coroutines, and Retrofit. Keep UI state unidirectional; repositories own remote data access; add domain use cases for financial rules shared across screens. Use Compose semantics and manual assistive-technology checks in addition to automated accessibility tests.

**Rationale**: This follows the Constitution's Android requirement and the existing `src/mobile/android` repository boundary. A finance client benefits from explicit, testable state transitions and centralized API/error mapping.

**Alternatives considered**: Flutter/Dart with BLoC or Riverpod is permitted by the project Constitution but would create a second platform implementation and does not match the selected repository path. Toolchain and dependency versions are maintained in the Android build manifests.

### D2. Backend is the only financial authority

**Decision**: The client calls versioned Spring Boot REST endpoints only. The backend derives the user and group-member identities from authentication, validates every request, runs financial writes atomically, enforces database v1.0 invariants, and returns authoritative balances and versions. Use JPA/Hibernate with Flyway-managed PostgreSQL 16 migrations and SpringDoc-generated OpenAPI.

**Rationale**: Clients cannot safely enforce ownership, multi-row invariants, idempotency, or concurrency rules. This preserves the required layered backend and single ledger source of truth.

**Alternatives considered**: Direct client-to-database access and client-side balance mutation are prohibited by the Constitution and data design. A second client-side persistent ledger is excluded because durable offline synchronization is deferred.

### D3. Paging and retained history

**Decision**: Transaction history has no product-level record-count cap. Expose bounded cursor pages, sorted deterministically by transaction date descending and a unique ID tie-breaker; apply search and filters on the server. Keep append/refresh error states and retry controls in the client. Tune indexes only through reviewed Flyway migrations consistent with the database design.

**Rationale**: This supports long-lived records without downloading the full ledger. Keyset/cursor paging avoids large offset scans and gives deterministic continuation as new entries are added.

**Alternatives considered**: Loading the complete list or imposing an arbitrary retention/count cap conflicts with the clarification and is not acceptable. Offset pagination is simpler but less suitable for large histories with concurrent inserts.

### D4. Safe financial writes

**Decision**: A user intent receives one stable request ID. The client reuses it only for retries of that same payload; the backend deduplicates atomically and returns the original outcome for a matching request, rejecting reuse with different content. Do not automatically retry validation, authorization, or conflict errors. Re-review when the server reports a stale version.

**Rationale**: A timeout does not reveal whether the server committed a write. Idempotency and server-side version/funds checks prevent duplicate financial effects.

**Alternatives considered**: Blind retry, client-only deduplication, and treating an HTTP POST as inherently idempotent are unsafe.

### D5. Data and calendar semantics

**Decision**: Keep monetary amounts exact; serialize API decimal amounts as decimal strings and validate currency precision before persistence. Use `users.time_zone` for calendar-period and per-day behavior; business dates remain user-entered `date` values and event timestamps remain UTC. Derive wallet balances, group debts, budget usage, and goal progress from the designated ledger rows.

**Rationale**: This matches PostgreSQL numeric/date/timestamp semantics and the database design's source-of-truth rules.

**Alternatives considered**: Floating-point money, client-local time-zone calculations, mixed-currency totals, and persisted duplicate balance snapshots can introduce rounding or consistency errors.

### D6. AI isolation and data minimization

**Decision**: The mobile client requests analysis from the backend. The backend also schedules monthly generation at the start of the new account-time-zone month. It prepares only eligible, aggregated, single-currency inputs and calls the separate FastAPI AI service over a private service boundary; identifiers are replaced with temporary references and names, notes, receipts, and direct identity are omitted. The internal request is authenticated with an environment-configured service credential. Persist only validated successful analyses; preserve the last valid result on provider failure and use labeled BASIC analysis only when eligible data exists.

**Rationale**: This follows the Constitution's AI service boundary and the feature's privacy/fallback requirements.

**Alternatives considered**: Calling Gemini/OpenAI from the app or sending raw ledger/receipt data would expose secrets or unnecessary personal data. An unauthenticated, publicly reachable AI-service endpoint is not acceptable.

### D7. Accessibility, performance, and recovery

**Decision**: Validate primary Android flows against WCAG 2.2 AA with Compose semantics checks plus manual TalkBack/Switch Access review. Measure SC-009 response times from user action through visible server response. A success response is emitted only after commit; deployment and storage recovery must preserve confirmed transactions.

**Rationale**: These are explicit acceptance targets in the clarified specification and need both automated and manual evidence.

**Alternatives considered**: Scanner-only accessibility claims, success-shaped fallbacks, and acknowledging writes before durable persistence do not satisfy the acceptance criteria.

### D8. Feature API contract and project bootstrap

**Decision**: Use `/api/v1` for the client-facing REST contract and publish it as OpenAPI. The Android and backend project files are scaffolded. Include minimum email/password registration and login for the Android client, hash passwords with BCrypt, issue short-lived signed JWTs, and keep the signing key in environment configuration. Full account recovery and administration remain separate.

**Rationale**: The protected wallet APIs cannot be used from the mobile app without a token issuer. SpringDoc/OpenAPI is a constitutional requirement; no existing source contract or build manifests were found in the worktree.

**Alternatives considered**: Public wallet endpoints or client-supplied user IDs would bypass ownership protection. Inferring API behavior from generated binaries or README examples is unreliable; do not treat compiled build output or logs as source.

## Resolved Technical Context

| Area | Decision |
|---|---|
| Client | Native Android; Kotlin, Compose, Coroutines, Retrofit. |
| Server | Spring Boot 3 / Java 21, Spring Security/JWT, JPA/Hibernate, Flyway, SpringDoc. |
| AI | Internal Python 3.10+ / FastAPI service; backend-mediated only. |
| Persistence | PostgreSQL 16 and database design v1.0; additive migration V4 adds category metadata and a transaction-attachment metadata table while keeping file bytes outside PostgreSQL. |
| Client persistence | No durable financial offline cache/sync in v1.0; keep unsubmitted drafts only in the active UI flow. |
| Pagination | Server-side filters and bounded opaque cursor pages with deterministic ordering. |
| Money | Exact decimal values; VND integer units, USD at most two decimals. |
| Authentication | BCrypt password hashes and environment-keyed JWTs; authorization derives user identity from the verified token subject. |
| Testing | Android unit/Compose/instrumentation; backend unit/API/PostgreSQL integration; end-to-end scenarios. |
| Build versions | Pin compatible toolchain/dependency versions when scaffolding; no existing manifests provide versions. |

No unresolved functional clarification blocks the client finance scope. The authorized group-source APIs are implemented; the Android transaction flow now loads eligible sources for the signed-in member and leaves final authorization and source-derived financial validation to the backend. The local Compose deployment stores receipt bytes in a private persistent volume; production object-storage replacement and deployment-level availability/observability targets remain infrastructure decisions.

## Research Sources

- [Android architecture recommendations](https://developer.android.com/topic/architecture/recommendations), [UI layer](https://developer.android.com/topic/architecture/ui-layer), and [data layer](https://developer.android.com/topic/architecture/data-layer).
- [Android Paging 3 overview](https://developer.android.com/topic/libraries/architecture/paging/v3-overview) and [network/database paging](https://developer.android.com/topic/libraries/architecture/paging/v3-network-db).
- [Compose accessibility](https://developer.android.com/develop/ui/compose/accessibility), [accessibility testing](https://developer.android.com/develop/ui/compose/accessibility/testing), and [WCAG 2.2](https://www.w3.org/TR/WCAG22/).
- [Google API request identification](https://google.aip.dev/155) and [retry guidance](https://google.aip.dev/194).
- [Spring MVC validation](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html), [Spring Security method authorization](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html), and [Spring transactions](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html).
- [Spring Data JPA locking](https://docs.spring.io/spring-data/jpa/reference/jpa/locking.html) and [scrolling/pagination](https://docs.spring.io/spring-data/commons/reference/repositories/scrolling.html).
- [PostgreSQL constraints](https://www.postgresql.org/docs/current/ddl-constraints.html), [numeric types](https://www.postgresql.org/docs/current/datatype-numeric.html), and [transaction isolation](https://www.postgresql.org/docs/current/transaction-iso.html).
- [Spring Boot database initialization and Flyway](https://docs.spring.io/spring-boot/how-to/data-initialization.html), [metrics](https://docs.spring.io/spring-boot/reference/actuator/metrics.html), and [testing](https://docs.spring.io/spring-boot/reference/testing/index.html).
- [FastAPI request-body validation](https://fastapi.tiangolo.com/tutorial/body/) and [FastAPI testing with pytest/TestClient](https://fastapi.tiangolo.com/tutorial/testing/).

WCAG 2.2 is used here as the product's accessibility acceptance target. Native Android conformance requires mapped platform checks and manual assistive-technology testing; an automated scanner alone is not proof of conformance.

