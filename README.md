# PlacementDesk

PlacementDesk is a single-college placement operations management system that replaces spreadsheet- and email-based placement coordination with a structured, auditable, transactional platform for students and the Training & Placement Office (TPO).

---

## Table of Contents
- [Architecture & Tech Stack](#architecture--tech-stack)
- [Actors & Key Capabilities](#actors--key-capabilities)
- [System Modules](#system-modules)
- [Core Recruitment Journey (Demo Walkthrough)](#core-recruitment-journey-demo-walkthrough)
- [Prerequisites](#prerequisites)
- [Quick Start: Clean-Clone Setup](#quick-start-clean-clone-setup)
- [Database Migrations & Seeding](#database-migrations--seeding)
- [Verified Demo Credentials](#verified-demo-credentials)
- [Test & Build Verification](#test--build-verification)
- [Health & Operational Probes](#health--operational-probes)
- [Troubleshooting & Ports](#troubleshooting--ports)
- [SDE Architecture & Interview Pack](#sde-architecture--interview-pack)
- [Post-Handbook Roadmap & Review Phase](#post-handbook-roadmap--review-phase)
- [Non-Goals](#non-goals)

---

## Architecture & Tech Stack

PlacementDesk is implemented as a **Modular Monolith** with strict domain package boundaries (Spring Modulith convention). Placement operations are tightly transactional, and single-institution scale is maximized without distributed systems overhead.

- **Backend**: Java 21 LTS, Spring Boot 4.1.1, Spring Security (stateful HTTP-only session cookies with SPA CSRF protection), Spring Data JPA, Flyway, JavaMail.
- **Database**: MySQL 8.4 LTS InnoDB (`utf8mb4_unicode_ci`), automated Flyway schema evolution (V1–V34).
- **Frontend**: React 19 (React 19.2.8, React Router 7.18.4), Vite 8.3.0, plain JavaScript JSX, Component-scoped CSS with design tokens (`tokens.css`), Prettier, Oxlint.
- **Local Infrastructure**: Docker Compose v2 (MySQL 8.4 on port 3307, Mailpit SMTP/Web on ports 1025/8025).

---

## Actors & Key Capabilities

- **Student**:
  - Registers, sets up personal profile, skills, verified academic history, and uploaded resume versions.
  - Reviews published company drives with transparent, explainable eligibility evaluations.
  - Submits atomic drive applications with selected primary resumes.
  - Tracks round-by-round progress, scheduled interview slots, offers, revisions, and status history.
- **TPO (Training & Placement Officer)**:
  - Approves student accounts and verifies submitted academic records against institutional records.
  - Manages company catalogs and orchestrates draft, published, and completed placement drives.
  - Conducts candidate eligibility reviews and oversees applications.
  - Publishes ordered round results (manual entry or CSV bulk upload with preview, validation, and correction audit log).
  - Configures interview panels, rooms, and interviewer availability; builds conflict-free schedules and manages the placement-day check-in board.
  - Issues, revises, and withdraws placement offers; monitors dashboards and failed-work reconciliation queues.

---

## System Modules

| Module | Responsibility |
| --- | --- |
| `identity` | Account registration, approvals, session management, password resets, RBAC. |
| `studentProfile` | Personal profiles, skills, branch/batch records, completeness checklists. |
| `academicRecord` | 10th, 12th, CGPA, backlogs, TPO verification workflow, submission locking. |
| `resume` | Private resume uploads, versioning, SHA-256 integrity, active resume selection. |
| `companyDrive` | Company catalog, drive creation, criteria rules, publishing, lifecycle states. |
| `eligibility` | Explainable criteria evaluation (CGPA, backlogs, branch, batch) and application submission. |
| `roundResult` | Ordered rounds, stage progression, publication modal, CSV staging, corrections. |
| `scheduling` | Panels, rooms, interviewer availability, conflict detection, interview allocations. |
| `placementDay` | Live placement-day check-in board, status tracking, operational controls. |
| `offer` | Offer issuance, student acceptance/decline, package transparency, revisions, withdrawals. |
| `notification` | In-app alerts, broadcast announcements, durable asynchronous email delivery. |
| `dashboard` | Student and TPO dashboards, failed-work recovery queue, audit exports. |
| `shared` | Kernel types, audit timestamps, global exception handlers, security and CORS configuration. |

---

## Core Recruitment Journey (Demo Walkthrough)

The entire placement lifecycle can be demonstrated end-to-end locally using the seed dataset:

```mermaid
sequenceDiagram
    autonumber
    actor Student
    actor TPO
    participant Core as PlacementDesk Backend
    participant DB as MySQL 8.4

    Note over Student,TPO: 1. Student Onboarding & Verification
    Student->>Core: Register & submit academic record (10th, 12th, CGPA, backlogs)
    TPO->>Core: Review queue & verify student academics
    Core->>DB: Lock academic record version (VERIFIED)

    Note over Student,TPO: 2. Company Drive & Criteria Publication
    TPO->>Core: Create drive draft & define eligibility criteria
    TPO->>Core: Publish drive
    Core->>DB: Persist immutable criteria snapshot (Version 1)

    Note over Student,TPO: 3. Explainable Eligibility & Atomic Application
    Student->>Core: View drive details & eligibility tokens
    Core-->>Student: Eligible (CGPA >= 7.5, Backlogs == 0, Branch in CS/IT)
    Student->>Core: Apply with selected primary resume
    Core->>DB: Atomic insert with unique constraint (uq_drive_application_student)

    Note over Student,TPO: 4. Round Evaluation & Result Publication
    TPO->>Core: Conduct Round 1 (Online Assessment) & upload/enter results
    TPO->>Core: Preview & publish round results
    Core->>DB: Advance qualified candidates, write immutable audit log

    Note over Student,TPO: 5. Conflict-Safe Interview Scheduling
    TPO->>Core: Configure interview panels, rooms & interviewer availability
    TPO->>Core: Run deterministic slot proposal & publish schedule
    Core->>DB: Pessimistic lock row-evaluation, prevent double-booking
    Core-->>Student: Interview slot notification & calendar .ics export

    Note over Student,TPO: 6. Placement Offer Issuance & Student Response
    TPO->>Core: Issue placement offer (Package LPA, joining date)
    Student->>Core: View offer & accept offer
    Core->>DB: Optimistic lock (@Version) update to ACCEPTED
```

---

## Prerequisites

Verify local runtimes before setup:

| Tool | Minimum Version | Verified Version | Verification Command |
| --- | --- | --- | --- |
| **Java (JDK)** | 21 LTS | OpenJDK 21.0.12.1 | `java -version` |
| **Node.js** | 20 LTS | 24.19.0 / 20.x | `node -v` |
| **npm** | 10.x | 11.17.0 / 10.x | `npm -v` |
| **Docker Compose** | 2.x | Docker 29.7.2 / Compose v2 | `docker compose version` |
| **Git** | 2.40+ | 2.47.0 | `git --version` |

---

## Quick Start: Clean-Clone Setup

### 1. Clone Repository
```bash
git clone https://github.com/mdasif-x1/placementdesk.git
cd placementdesk
```

### 2. Configure Environment Files
Copy the example environment templates:

```bash
# Backend / root configuration
cp .env.example .env

# Frontend configuration
cp frontend/.env.example frontend/.env
```

Default settings in `.env` and `frontend/.env` are pre-tuned for local Docker development.

### 3. Start Supporting Infrastructure
Launch MySQL 8.4 and Mailpit using Docker Compose:

```bash
docker compose up -d
```

Verify containers are healthy:
```bash
docker compose ps
```
- `placementdesk-mysql`: Listening on port `3307` (forwarded to container port `3306`).
- `placementdesk-mailpit`: SMTP on port `1025`, Web UI on port `8025`.

### 4. Start the Backend Application
The Maven wrapper builds and launches the Spring Boot application on port `8081`:

**Windows (PowerShell / CMD):**
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**
```bash
cd backend
./mvnw spring-boot:run
```

Flyway will automatically discover and run all 34 migrations (`V1` through `V34`), initializing all 45 tables.

### 5. Seed Core Journey Data (Optional for Demo)
To populate demo users, companies, active drives, applications, rounds, and results:

**Windows (PowerShell):**
```powershell
Get-Content scripts/seed-core-journey.sql | docker exec -i placementdesk-mysql mysql -uplacementdesk -pplacementdesk_local placementdesk
```

**macOS / Linux / Git Bash / CMD:**
```bash
docker exec -i placementdesk-mysql mysql -uplacementdesk -pplacementdesk_local placementdesk < scripts/seed-core-journey.sql
```

### 6. Start the Frontend Application
In a separate terminal, install dependencies and launch Vite:

```bash
cd frontend
npm install
npm run dev
```

The frontend will start at `http://localhost:5173`. Open in your browser to sign in.

---

## Database Migrations & Seeding

- **Automated Flyway**: All database DDL is managed through idempotent Flyway migrations (`backend/src/main/resources/db/migration/V1__...` to `V34__...`). Migrations execute automatically on application startup.
- **Idempotent Core Seed Script**: Located at `scripts/seed-core-journey.sql`. Can be safely re-run without duplicate key collisions.

---

## Verified Demo Credentials

All seed accounts are pre-configured with the password `Password@123`:

| Role | Email | Password | Description |
| --- | --- | --- | --- |
| **TPO** | `tpo.demo@placementdesk.edu` | `Password@123` | Placement Officer with full administrative, drive, round, schedule, and offer permissions. |
| **Student** | `aarav.sharma@placementdesk.edu` | `Password@123` | CS Batch 2026 student with 8.85 CGPA, verified academics, primary resume, and qualified Round 1 status. |
| **Student** | `diya.patel@placementdesk.edu` | `Password@123` | IT Batch 2026 student with 8.20 CGPA, verified academics, and active application history. |

---

## Test & Build Verification

Run the full automated test and quality suite across backend and frontend:

### Backend Test Suite
```bash
cd backend
.\mvnw.cmd test    # Windows
./mvnw test         # macOS / Linux
```
- **Coverage**: 421 unit, repository, slice, integration, authorization matrix, and concurrency tests.
- **Expected Result**: 0 failures, 0 errors, 0 skipped.

### Frontend Test Suite & Linter
```bash
cd frontend
npm test            # Runs all 70 unit and UI lifecycle tests across 16 suites
npm run lint        # Fast Oxlint code quality verification (0 errors expected)
npm run build       # Vite production bundle build (dist/ verified)
```

---

## Health & Operational Probes

When the backend is running, the following endpoints are available:

- `GET http://localhost:8081/actuator/health` — Overall health check (DB, Mailpit, Disk, SSL, Liveness, Readiness).
- `GET http://localhost:8081/actuator/health/readiness` — Traffic readiness probe.
- `GET http://localhost:8081/actuator/health/liveness` — Process liveness probe.
- `GET http://localhost:8081/actuator/info` — Release and version metadata (`0.1.0-RC1`).
- `GET http://localhost:8081/api/auth/csrf` — Initial CSRF cookie and token handshake for SPA sessions.
- `http://localhost:8025` — Mailpit web interface to inspect system emails (password resets, notifications).

---

## Troubleshooting & Ports

| Service | Port | Host Address | Notes |
| --- | --- | --- | --- |
| **Frontend** | 5173 | `http://localhost:5173` | Vite dev server with proxy to backend. |
| **Backend API** | 8081 | `http://localhost:8081` | Spring Boot application port. |
| **MySQL DB** | 3307 | `localhost:3307` | Forwarded to container port 3306 to prevent host MySQL conflicts. |
| **Mailpit SMTP** | 1025 | `localhost:1025` | Spring Boot `spring.mail.port` target. |
| **Mailpit Web** | 8025 | `http://localhost:8025` | Web inbox for reading sent notification emails. |

### Common Issues
- **MySQL Connection Refused**: Verify Docker is running with `docker compose ps`. If port 3307 is taken, adjust `ports` in `docker-compose.yml` and `SPRING_DATASOURCE_URL` in `.env`.
- **CORS Issues**: Ensure the backend's `PLACEMENTDESK_CORS_ALLOWED_ORIGINS` includes `http://localhost:5173` (configured by default in `application-local.yml`).
- **CSRF Token Mismatch on Custom API Calls**: Ensure `GET /api/auth/csrf` is called first to initialize the `XSRF-TOKEN` cookie, then send the `X-XSRF-TOKEN` header on mutation requests (`POST`, `PUT`, `DELETE`).

---

## SDE Architecture & Interview Pack

For comprehensive system design decisions, tradeoffs, database transaction boundaries, race condition defenses, and behavioral SDE interview narratives, refer to:

👉 [**docs/interview-pack.md**](docs/interview-pack.md)

Key topics analyzed in depth:
1. **Modular Monolith vs. Microservices** in enterprise campus systems.
2. **Database-Backed Leased Queue vs. Kafka/Redis** (eliminating the distributed dual-write problem).
3. **Pessimistic vs. Optimistic Locking** in interview scheduling and offer acceptances.
4. **Server-Sent Events (SSE) with Fallback Polling** for the live placement-day board.
5. **Double-Submit Cookie CSRF and Stateful Sessions** vs. Stateless JWTs.

---

## Post-Handbook Roadmap & Review Phase

PlacementDesk has reached a verified release candidate milestone completing all 30-day handbook packages (T01 through T60). Subsequent work enters a dedicated post-handbook phase:
1. **Real-World Product Walkthrough**: Comprehensive walkthrough under live user observation across mobile, tablet, and desktop viewports.
2. **Interactive Observations & Workflow Polish**:
   - Modal lifecycle refinement (ensuring modals dismiss cleanly to expected targets post-submission).
   - TPO drive status change and associated round state visual synchronization.
   - Comprehensive error state and permission boundary visual feedback.
3. **Product Review & Decision Gate**: Deliberate decisions to retain, simplify, or adjust specific workflows based on practical user observations before final production rollout.

---

## Non-Goals

- Accepted-offer CTC/package-based drive-blocking policy is intentionally **not implemented**. Compensation is display-only, never an eligibility blocker.
- No Kafka, Redis, Kubernetes, microservices, AI dependencies, or recruiter-facing portal.
