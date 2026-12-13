# FinSync — Smart Personal Finance & Group Expense Management with AI

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://developer.android.com/kotlin)
[![Flutter](https://img.shields.io/badge/Flutter-3.x-02569B?style=for-the-badge&logo=flutter&logoColor=white)](https://flutter.dev/)
[![React](https://img.shields.io/badge/React-18.x-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev/)
[![Python](https://img.shields.io/badge/Python-FastAPI-3776AB?style=for-the-badge&logo=fastapi&logoColor=white)](https://fastapi.tiangolo.com/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)
[![Google Gemini](https://img.shields.io/badge/Google_Gemini-API-8E75C2?style=for-the-badge&logo=google&logoColor=white)](https://ai.google.dev/)
[![License](https://img.shields.io/badge/License-Academic_Use_Only-blue?style=for-the-badge)](#-academic-disclaimer)

> **CS300 — CSC13002: Introduction to Software Engineering | Fall 2026**  
> **Faculty of Information Technology, VNU-HCM University of Science (HCMUS)**  
> **Group 04 — FinSync**

---

## 📖 Table of Contents

- [Overview](#-overview)
- [The Problem & Value Proposition](#-the-problem--value-proposition)
- [Key Features](#-key-features)
  - [1. Personal Finance Management](#1-personal-finance-management)
  - [2. Group Expense & Smart Debt Settlement](#2-group-expense--smart-debt-settlement)
  - [3. AI Financial Advisor](#3-ai-financial-advisor)
  - [4. Web Administration Portal](#4-web-administration-portal)
- [System Architecture & Tech Stack](#-system-architecture--tech-stack)
- [Repository Structure](#-repository-structure)
- [Getting Started](#-getting-started)
  - [Prerequisites](#prerequisites)
  - [Option A: One-Click Run with Docker Compose](#option-a-one-click-run-with-docker-compose-recommended)
  - [Option B: Manual Local Setup](#option-b-manual-local-setup)
- [Agile & Scrum Engineering Process](#-agile--scrum-engineering-process)
- [Team Members & Contribution](#-team-members--contribution)
- [Academic Disclaimer](#-academic-disclaimer)

---

## 🌟 Overview

**FinSync** is a unified financial management ecosystem engineered to bridge the critical gap between **individual personal finance tracking** (similar to *Money Lover*) and **collaborative group expense splitting** (similar to *Splitwise*), empowered by an intelligent **AI Financial Advisor**.

### 🛡️ Core Business Principle
FinSync acts purely as a **manual bookkeeping, debt calculation, and financial advisory engine**. The system **never** directly accesses real banking credentials, holds user funds, or triggers automated bank account deductions. All settlements are finalized externally by users and recorded within the platform for transparent reconciliation.

---

## 💡 The Problem & Value Proposition

| Pain Point in Existing Solutions | FinSync Solution |
|---|---|
| **Fragmented Experience:** Personal finance apps lack multi-user bill splitting; bill-splitting apps lack personal net-worth dashboards, wallets, and custom budgets. | **Single Unified Ecosystem:** Harmonizes private personal ledgers and shared group funds in one place without context switching. |
| **Complex Group Debts:** Roommates, travel buddies, and event organizers face messy transfer chains ("A owes B, B owes C, C owes A"). | **Smart Debt Simplification:** Graph-based debt optimization algorithm minimizes total transaction hops and payment counts. |
| **Passive Record Keeping:** Traditional expense apps only record past logs without providing proactive future spending insights. | **AI Financial Advisor:** Context-aware LLM scans monthly spending patterns, flags budget anomalies, and suggests optimal categorical allocations. |

---

## 🚀 Key Features

```mermaid
graph TD
    User([FinSync User]) --> Personal[Personal Financial Domain]
    User --> Group[Group Expense Domain]
    User --> AI[AI Advisory Engine]

    subgraph "Personal Finance"
        Personal --> Wallets[Multi-wallet Bookkeeping]
        Personal --> TxTrack[Income/Expense Tracking]
        Personal --> Budgets[Budget Alerts 80%/100%]
        Personal --> Goals[Savings Goals Tracker]
    end

    subgraph "Group Finance"
        Group --> GroupWallet[Shared Group Wallets]
        Group --> SplitEngine[Equal / Custom / % Split]
        Group --> Optimize[Debt Simplification]
        Group --> Settle[Manual Settlement Verification]
    end

    subgraph "AI Assistant"
        AI --> Anomaly[Spending Spike Detection]
        AI --> Recommendation[Budget Recommendation]
        AI --> SavingsAdvice[Savings Goal Health Check]
    end
```

### 1. Personal Finance Management
- **Multi-Wallet Bookkeeping:** Manage distinct manual ledgers (Cash, Bank Accounts, Credit Cards) with real-time aggregate net-worth visualization.
- **Transaction Logging:** Fast expense/income recording with customizable categories, notes, timestamps, and receipt image attachments.
- **Budgeting & Threshold Alerts:** Category-based weekly and monthly caps with automated visual triggers at 80% and 100% capacity.
- **Savings Goals:** Set quantifiable milestones (e.g., emergency fund, travel) and track deposit progress over time.

### 2. Group Expense & Smart Debt Settlement
- **Shared Group Ledgers:** Organize shared expenses for roommates, trips, and projects with granular Owner vs. Member access roles.
- **Flexible Splitting Engine:** Split expenses equally, by exact custom monetary amounts, or by percentage ratios.
- **Smart Debt Minimization:** Automated simplification algorithm minimizes the total number of cross-member bank transfers required.
- **Settlement Tracking:** Real-time "Who owes Whom" matrices, payment reminder alerts, and manual confirmation workflows.

### 3. AI Financial Advisor
- **Pattern Scanning:** Evaluates full previous month transactional logs across personal and shared categories.
- **Anomaly Detection:** Flags sudden categorical expenditure surges (e.g., *"Dining out increased by 40% compared to your 3-month average"*).
- **Proactive Budget Suggestions:** Recommends rational category allocations for the upcoming month based on historical cash flow and savings targets.

### 4. Web Administration Portal
- **User Moderation:** View, lock, and unlock user accounts.
- **Default Taxonomy:** Manage global system expense/income categories.
- **Platform Analytics:** Real-time metrics on user growth, group activity, and platform usage.

---

## 🏗️ System Architecture & Tech Stack

```mermaid
graph LR
    subgraph Clients
        Android["📱 Android Client (Kotlin / Compose)"]
        Flutter["📱 Mobile App (Flutter / Dart)"]
        AdminWeb["💻 Admin Panel (React.js)"]
    end

    subgraph Backend Services
        Gateway["REST API Server (Spring Boot 3 / Java 21)"]
        Security["Spring Security + JWT"]
        AIMicro["🤖 AI Microservice (Python / FastAPI)"]
    end

    subgraph External & Storage
        DB[("PostgreSQL 16")]
        AI["🧠 Google Gemini API"]
    end

    Android -->|HTTPS / REST API| Security
    Flutter -->|HTTPS / REST API| Security
    AdminWeb -->|HTTPS / REST API| Security
    Security --> Gateway
    Gateway --> DB
    Gateway --> AIMicro
    AIMicro --> AI
```

- **Mobile Clients:** 
  - **Android Client:** Kotlin, Jetpack Compose (Modern Reactive UI), Coroutines, Retrofit HTTP client.
  - **Cross-Platform Client (Alternative):** Flutter (Dart), BLoC / Riverpod state architecture, Dio HTTP client.
- **Backend API Service:** Spring Boot 3 (Java 21), RESTful layered architecture (`controller` $\rightarrow$ `service` $\rightarrow$ `repository`), Spring Security with stateless JWT authentication, Flyway migration, SpringDoc OpenAPI (Swagger).
- **AI Microservice & Data Processing:** Python (FastAPI) responsible for Notification Regex parsing algorithms (bank SMS/notification extraction) and formatted prompt interfacing with Google Gemini API / OpenAI API.
- **Web Admin Portal:** React.js — Modern administrative dashboard for system monitoring and user account management.
- **Database:** PostgreSQL 16 (Cloud instance / Docker container) with Spring Data JPA / Hibernate ORM.
- **DevOps & Tooling:** Docker & Docker Compose, Git, GitHub Actions, Jira Software.

---

## 📂 Repository Structure

The repository enforces a clean, modular structure separating source code, documentation, test suites, and visual evidence:

```text
FinSync/
├── .gitignore                                    # Global project gitignore (secrets, IDE, OS)
├── docker-compose.yml                            # Centralized Docker Compose orchestration
├── GEMINI.md                                     # AI Assistant context, architecture & coding standards
├── README.md                                     # Master project overview & developer onboarding
├── WeeklyReport.md                               # Agile Scrum meeting minutes & weekly retrospectives
├── report.md                                     # Main Project Assignment 1 (PA1) report
├── E.md                                          # Development tools and process setup documentation
├── pa1_2026_project_assignment_specification.md  # Official course assignment specification
├── src/                                          # Application source code root
│   ├── backend/                                  # Spring Boot 3 REST API service (Java 21)
│   │   ├── src/main/java/com/finsync/            # Controllers, services, repositories, entities, DTOs
│   │   ├── src/main/resources/                   # application.properties (parameterized via .env)
│   │   ├── Dockerfile                            # Multi-stage container build (Temurin JRE 21)
│   │   ├── pom.xml                               # Maven project dependencies
│   │   ├── .env.example                          # Safe environment variable template
│   │   └── .gitignore                            # Java/Maven specific ignore rules
│   ├── mobile/                                   # Client mobile application (Android / Flutter)
│   │   └── .gitignore                            # Mobile specific ignore rules
│   └── admin-web/                                # React.js administration web portal
│       └── .gitignore                            # Node.js / React specific ignore rules
├── docs/                                         # Comprehensive software engineering documentation
│   ├── requirements/                             # Vision document, use cases, functional & non-functional specs
│   ├── analysis-and-design/                      # Architecture, API design, database schema, diagrams
│   ├── management/                               # Scrum meeting notes, sprint backlogs
│   └── test/                                     # Test plans, test cases, and test run reports
└── screenshots/                                  # Visual evidence and report artifacts
    ├── app/                                      # Existing app survey (Money Lover & Splitwise screens)
    ├── git/                                      # GitHub structure and Git log evidence
    ├── googlemeet/                               # Google Meet conference meeting screenshot
    ├── jira/                                     # Jira board sprint progress screenshots
    └── zalo/                                     # Zalo communication group screenshot
```

---

## 🛠️ Getting Started

### Prerequisites
- **Docker Desktop** with Docker Compose, to run the backend, database, and AI service.
- **Android Studio** with Android SDK Platform 35 and an Android emulator or device, to run the Android app. Android Studio includes a suitable JDK for building the client.

---

### Option A: One-Click Run with Docker Compose (Recommended)

Docker runs PostgreSQL, the Spring Boot backend, and the FastAPI service; Java, Python, and PostgreSQL do not need to be installed separately.

Existing PostgreSQL volumes keep their original databases and password. Ensure `DB_PASSWORD` in the root-level `.env` matches the password used to initialize the volume. If it only contains the earlier `FinSync` database, create `finsync` without deleting existing data:
   ```bash
   docker exec finsync-postgres psql -U postgres -d postgres -c 'CREATE DATABASE finsync;'
   ```

The backend requires a private JWT signing key and a shared internal AI-service token. Generate values with `openssl rand -hex 32`, then add `JWT_SECRET=<generated-value>` and `AI_SERVICE_KEY=<generated-value>` to the root `.env` file. Keep `.env` local and never commit or share these values. To enable provider-backed analysis, also set `FINSYNC_AI_PROVIDER_URL` and `FINSYNC_AI_API_KEY`; without provider credentials, eligible requests use labeled BASIC analysis.

1. Start Docker Desktop, then run from the repository root:
   ```bash
   docker compose up --build -d
   ```
2. Check the services:
   ```bash
   docker compose ps
   ```
3. Open Swagger at `http://localhost:8080/api/swagger-ui.html`. The AI service health endpoint is `http://localhost:8001/health`.
4. Open `src/mobile/android` in Android Studio, install SDK Platform 35 if prompted, start an emulator, and run the `app` configuration. The emulator is configured to reach the backend at `10.0.2.2:8080`.
5. Register an account in the app using an email and a password of at least 12 characters.

For a physical Android device, set `API_BASE_URL=http://<computer-LAN-IP>:8080/api/` in your user Gradle properties file (`~/.gradle/gradle.properties` on macOS/Linux or `%USERPROFILE%\.gradle\gradle.properties` on Windows), then sync the project. The device and computer must be on the same network.

---

### Option B: Manual Local Setup

Install JDK 21, Maven 3.9+, PostgreSQL 16, and Python 3.10+ only if you want to run the services outside Docker. Start PostgreSQL with a `finsync` database, then from the repository root:
   ```bash
   cd src/backend
   JWT_SECRET="$(openssl rand -hex 32)" DB_URL=jdbc:postgresql://localhost:5432/finsync DB_USERNAME=postgres DB_PASSWORD=postgres mvn spring-boot:run
   ```
The backend reads `JWT_SECRET`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `AI_SERVICE_KEY` from the environment. Set the same `AI_SERVICE_KEY` for the backend and `FINSYNC_SERVICE_KEY` for the AI service. Configure `FINSYNC_AI_PROVIDER_URL` and `FINSYNC_AI_API_KEY` on the AI service to enable provider-backed analysis; otherwise it returns a service-unavailable response and the backend uses its labeled BASIC fallback. To run the AI service separately:
   ```bash
   cd src/ai-service
   python -m pip install "fastapi>=0.111.0" "uvicorn[standard]>=0.30.0" "pydantic>=2.7.0" "httpx>=0.27.0"
   uvicorn app.main:app --host 0.0.0.0 --port 8001
   ```

The current repository contains the Android client, backend, and AI service. Flutter and the React admin portal described in the architecture are not included yet.

---

## 🔄 Agile & Scrum Engineering Process

The project strictly follows Agile/Scrum principles across structured 2-to-3-week Sprints:
- **Sprint Cadence:** 1 Sprint Planning $\rightarrow$ 2 Weekly Scrum Standups $\rightarrow$ 1 Sprint Review & Retrospective.
- **Traceability:** Every technical commit, design task, or document draft is mapped to a dedicated **Jira Issue**.
- **Peer Review & Git Flow:** All functional changes are delivered via dedicated feature branches (`feature/*`, `fix/*`, `docs/*`) and merged strictly through peer-reviewed **Pull Requests**.

---

## 👥 Team Members & Contribution

> **Group 04 — Introduction to Software Engineering (CS300 / CSC13002)**  
> *All members act as Full-Stack Engineers across all development lifecycle phases.*

| # | Student ID | Full Name | Email | Primary Responsibility (Lead) |
|---|:---:|---|---|---|
| 1 | **24120087** | **Phạm Định Tiểu Long** | phamlongkh2006@gmail.com | **Group Leader** / Project Manager / Scrum Master |
| 2 | **24120038** | **Nguyễn Phú Đạt** | nguyennphuudatt@gmail.com | **UI/UX Designer & Frontend Lead** (Android / Jetpack Compose) |
| 3 | **24120403** | **Nguyễn Lê Đức Nhật** | nldnhat182006@gmail.com | **Backend Lead & Architecture** (Spring Boot 3 & PostgreSQL) |
| 4 | **24120342** | **Vương Đắc Gia Khiêm** | vuongkhiemvl10@gmail.com | **QA Lead & DevOps Engineer** (CI/CD, Test Automation) |
| 5 | **24120051** | **Ngô Thái Hòa** | ngothaihoa235@gmail.com | **AI Feature Lead & Technical Documentation Lead** |

---

## ⚖️ Academic Disclaimer

This project is developed exclusively for academic evaluation under the **CS300 - CSC13002: Introduction to Software Engineering** course at the **Faculty of Information Technology, VNU-HCM University of Science (HCMUS)**. All trademarks, brand names, and references (such as Money Lover, Splitwise, Google Gemini) belong to their respective owners and are referenced solely for comparative analysis and educational purposes.
