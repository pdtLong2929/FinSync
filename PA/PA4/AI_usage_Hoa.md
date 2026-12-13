## 5. Ngo Thai Hoa (`24120051` — Requirement Engineer / Tech Writer)
> *Performed by: Ngo Thai Hoa (24120051) | Reviewed by: Pham Dinh Tieu Long (24120087) | Edited by: Ngo Thai Hoa (24120051)*

### Log 1: Evaluation Criteria & Architectural Trade-off Analysis for Tech Stack
* **Date & Time:** `2026-11-19 15:45`
* **Tool / Model:** Claude 3.5 Sonnet (Anthropic)
* **Prompt Text:** *"What software architecture evaluation criteria and technical trade-offs should be examined when justifying declarative UI (Jetpack Compose vs. XML), JVM enterprise frameworks (Spring Boot 3 / Java 21 vs. Node.js), and relational persistence (PostgreSQL 16 vs. NoSQL) for a non-custodial financial ledger requiring strict ACID invariants?"*
* **AI Output Summary:** Outlined key architectural comparison dimensions including state determinism, type safety, pessimistic/optimistic concurrency, fixed-point decimal precision, and operational security boundaries.
* **Student Validation & Modification:** Cross-verified each criterion against FinSync's actual build manifests (`pom.xml`, `app/build.gradle.kts`, `docker-compose.yml`), authored the full Tech Stack specification in our own wording distinguishing Implemented Baseline vs. Target Architecture, and reviewed technical accuracy with the Backend Lead (`Nguyen Le Duc Nhat`).

### Log 2: C4 Level 1 Abstraction Rules & A4 Print Layout Conventions
* **Date & Time:** `2026-11-20 09:30`
* **Tool / Model:** Gemini 1.5 Pro (Google)
* **Prompt Text:** *"According to Simon Brown's C4 Model conventions, how should trust boundaries and external dependencies (such as OAuth2 providers, object storage, and isolated LLM APIs) be abstracted at Level 1 without leaking Level 2 container details? Additionally, what Mermaid flowchart layout practices prevent horizontal text clipping when rendering on A4 portrait pages?"*
* **AI Output Summary:** Explained C4 Level 1 abstraction boundaries (grouping internal services under one Software System box) and suggested multi-line labels with 2×2 subgraph stacking to constrain horizontal diagram width for A4 printing.
* **Student Validation & Modification:** Independently designed and drew the FinSync System Context diagram (`Regular User`, `Group Owner / Member`, `System Administrator`, and 4 external systems), applied `pdf-styles.css` A4 sizing constraints, wrote the trust-boundary narrative, and submitted for peer review by `Pham Dinh Tieu Long`.

### Log 3: Academic English Translation & Technical Register Refinement
* **Date & Time:** `2026-11-27 18:05`
* **Tool / Model:** Gemini 1.5 Pro (Google)
* **Prompt Text:** *"Translate my Vietnamese technical stack draft into formal academic English suitable for a RUP Software Architecture Document, preserving exact dependency versions, security protocol names, and the distinction between implemented features and planned components without adding unverified claims."*
* **AI Output Summary:** Returned a grammatically formal English translation preserving the original section structure, technical identifiers, and architectural disclaimers.
* **Student Validation & Modification:** Audited every translated paragraph against the Vietnamese draft and repository source files (`SecurityConfig.java`, `FileSystemReceiptStorage.java`, `SecureTokenStore.kt`) to verify zero semantic drift, tightened terminology, and finalized the document.

### Log 4: Cross-Document Traceability Criteria for `Changes.md`
* **Date & Time:** `2026-11-27 18:35`
* **Tool / Model:** Claude 3.5 Sonnet (Anthropic)
* **Prompt Text:** *"Review the structural consistency between our PA3 baseline summary and our PA4 draft `Changes.md` notes. Identify potential traceability gaps, contradictions with use-case revision tables, or missing fields required for an objective change log."*
* **AI Output Summary:** Flagged discrepancies between the "Unchanged" claim for `UC-ACC` and revised `UC-ACC-01/02` entries in `report.md`, inconsistent table columns across `TI` items, and branch-level version mismatches.
* **Student Validation & Modification:** Verified each flagged gap directly against `PA3/report.md`, `PA4/report.md`, and Git branch `feat/pa4-group-expense-debt`; added `TI-13`, standardized all `TI-01`–`TI-13` comparison tables, and documented the pre-submission synchronization checklist (`SYNC-01`–`SYNC-05`).