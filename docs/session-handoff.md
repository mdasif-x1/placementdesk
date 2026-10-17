# PlacementDesk — Session Handoff & Context Recovery Guide

**Document Purpose:** This document enables any future AI coding assistant (Antigravity, ChatGPT, Claude) or human software engineer to resume development on **PlacementDesk** immediately without losing context, violating task boundaries, or re-running extensive audits.

---

## 1. Project Identity & Authoritative Specification

* **Project Name:** PlacementDesk
* **Repository Path:** `c:\Users\MD ASIF\Projects\placementdesk`
* **Current Git Branch:** `feature/profile-polish-and-drive-drafts`
* **Authoritative Source of Truth:** `docs/PlacementDesk-30-Day-Implementation-Handbook.md` (Do **never** modify, rewrite, or delete this file!)
* **Architecture:** Modular Monolith (Spring Boot 4.1.1 + Java 21, React 19.2.8 + Vite 8.3.0, MySQL 8.4 via Flyway migrations, Spring Session JDBC). See `docs/adr/0001-architecture.md`.
* **Scope Definition:** Single-college placement management system with strictly separated Student and TPO roles. Non-goals include CTC blocking, multi-college tenancy, and distributed messaging/microservices.

---

## 2. Current Implementation State & Authorized Boundaries

### A. Completed and Reconciled Scope (Days 1 through 10)
All tasks scheduled for Days 1 through 10 (Tasks T01 through T20) have been audited against the handbook, reconciled, remediated, and verified with automated test suites, production builds, and user-confirmed manual QA:
* **Day 1 (T01, T02):** Scope freeze, modular monolith ADR, workspace bootstrap.
* **Day 2 (T03, T04):** MySQL 8.4 Docker Compose setup, Flyway V1–V3 migrations, JPA BaseEntity auditing, responsive frontend AppShell.
* **Day 3 (T05, T06):** CI GitHub Action workflow, Spring Boot Actuator health endpoints, OpenAPI swagger-ui docs, Docker Compose local dev stack.
* **Day 4 (T07, T08):** Student registration with validation, BCrypt hashing, Spring Session JDBC (V4), session auth endpoints (`/login`, `/logout`, `/me`), frontend protected routes.
* **Day 5 (T09, T10):** Out-of-band profile-controlled TPO bootstrap, TPO student admin queue, student account approval/deactivation with audit logs (V5) and session revocation, SHA-256 password reset tokens (V6, V7).
* **Day 6 (T11, T12):** Student profile onboarding with completeness checklist (V8), academic verification workflow (V9) with TPO approval queue and immutable verified snapshots.
* **Day 7 (T13, T14):** Student academic correction requests (V10) with version incrementing snapshots on TPO approval, versioned private resume storage (V11) via Supabase signed URLs.
* **Day 8 (T15, T16):** Profile experience sections (V12) with projects, internships, certifications, skills, student dashboard completeness calculation, TPO 360-degree student view, company management (V13), drive draft creation (V14) with criteria validation.
* **Day 9 (T17, T18):** Audited drive lifecycle management (V15) with criteria snapshot freezing on publish, mandatory audit reasons for close/cancel, and explainable eligibility engine with preview API.
* **Day 10 (T19, T20):** Student drive discovery (`StudentDriveListingService`, search/branch/batch/status filters, pagination, URL search param retention, skeleton loader) and atomic drive applications (`DriveApplicationService`, Flyway V17 `resume_version_id` snapshotting, submission-time eligibility/deadline rechecks, duplicate rejection, double-click protection, structured receipt card).

Detailed Day 10 architectural notes and interview guides are maintained in `docs/day-10-complete-notes.md`.

### B. Current Git State & Strict Freeze: Day 11+
* **Git Status:** The 12 Day 10 implementation files (code, migration V17, and unit tests) are safely staged in the Git index on branch `feature/profile-polish-and-drive-drafts`. Personal learning notes (`docs/day-10-complete-notes.md`) and the handbook are protected via `.gitignore`, while project documentation updates remain unstaged in the working tree.
* **Commit/Push Policy:** Awaiting explicit user command before creating the commit or pushing to remote.
* **Day 11+ Scope:** **STRICT IMPLEMENTATION FREEZE**. Day 11 tasks (T21 Application tracking and withdrawal, T22 Applicant management and safe export) must NOT be started until authorized.

---

## 3. Defects Remediated in Day 1–9 Scope

1. **Multi-Branch Eligibility Matching Defect (Day 9 T18):**
   * *Location:* `backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/DriveEligibilityService.java`
   * *Root Cause:* Criteria snapshots stored eligible branches as newline-separated strings (`\n`), but the evaluation engine used `.split(",")`. This resulted in eligible students in multi-branch drives receiving `BRANCH_NOT_ALLOWED`.
   * *Fix:* Changed split regex to `split("[,\\r\\n]+")` with trim and lowercase normalization. Added tests in `DriveEligibilityServiceTest.java`.
2. **Hermetic Test Configuration (Day 7 T14):**
   * *Location:* `backend/src/main/resources/application-test.yml`
   * *Root Cause:* `@NotBlank` validations on `SupabaseStorageProperties` caused context loading to fail when host OS environment variables were absent.
   * *Fix:* Provided safe dummy fallback test properties in `application-test.yml`.

---

## 4. Key Documentation Index

| Document | Path | Description |
|---|---|---|
| Authoritative Handbook | `docs/PlacementDesk-30-Day-Implementation-Handbook.md` | Master 30-day plan, acceptance criteria, architecture rules. Never modify! |
| Day 10 Complete Notes | `docs/day-10-complete-notes.md` | Master Day 10 architecture breakdown, sequence diagrams, ACID transactions, and interview Q&A. |
| Current State | `docs/current-state.md` | Accurate status of all completed days, test results, and known boundaries. |
| Implementation Ledger | `docs/implementation-ledger.md` | Master status and evidence ledger for all 60 work packages (T01–T60). |
| Rolling Implementation Audit | `docs/implementation-audit.md` | Rolling audit and remediation log tracking defects, fixes, and test evidence across milestones. |
| Architecture Decisions Index | `docs/architecture-decisions.md` | Consolidated ADR index linking to ADR 0001 and proposed architectural patterns. |
| Manual Operations Runbook | `docs/manual-operations.md` | Runbook for Docker Compose, Mailpit, TpoBootstrapRunner, and Supabase setup. |
| Day 1–9 Reconciliation Matrix | `docs/day-1-to-9-audit-reconciliation.md` | Detailed mapping of T01–T18 requirements against files, migrations, and tests (historical audit). |
| API Contracts | `docs/api-contracts.md` | Complete reference for all Day 1–10 REST endpoints, request/response bodies, and HTTP codes. |
| Database Conventions | `docs/db-conventions.md` | Schema naming, Flyway migration numbering, and BaseEntity patterns. |
| Architectural Decisions | `docs/adr/0001-architecture.md` | Modular monolith design, package boundaries, and tech stack invariants. |

---

## 5. Verification Commands & How to Run

Before starting new work or resuming development, run these commands to verify the baseline:

### Backend Checks
```powershell
cd c:\Users\MD ASIF\Projects\placementdesk\backend
# Run test suite
.\mvnw.cmd test

# Run clean compile if ever hitting corrupted class artifacts
.\mvnw.cmd clean test-compile
```
*Current Result:* `BUILD SUCCESS`, 70 tests run, 0 failures, 0 errors.

### Frontend Checks
```powershell
cd c:\Users\MD ASIF\Projects\placementdesk\frontend
# Run linter
npm run lint

# Run production build
npm run build
```
*Current Result:* Build succeeds in ~600ms (1,910 modules). Lint reports 0 errors and 8 known pre-existing warnings (fast-refresh exports and effect setStates).

### Repository Integrity Checks
```powershell
cd c:\Users\MD ASIF\Projects\placementdesk
git status
git diff --check
```

---

## 6. Next Authorized Tasks (Day 11)

When explicit authorization is given to proceed to Day 11, the developer or assistant should implement:

### Task T21: Application Tracking and Withdrawal
* **Handbook Reference:** Section "Day 11 — Application Tracking, Withdrawal, and Applicant Management", Task T21.
* **Goal:** Enable students to track real-time application status (`SUBMITTED`, `SHORTLISTED`, `REJECTED`, `OFFERED`), review their application receipt snapshot, and withdraw applications during allowed withdrawal windows with mandatory audit reasons.
* **Key Components:**
  * Backend: `DriveApplicationService` (`withdraw`), `DriveApplicationRepository`.
  * Frontend: Student application tracking dashboard view.

### Task T22: Applicant Management and Safe Export
* **Handbook Reference:** Task T22.
* **Goal:** Allow TPO administrators to review drive applicant rosters, filter by round/status, and securely export applicant spreadsheets without CSV injection vulnerabilities.
* **Key Components:**
  * Backend: CSV export utility escaping dangerous formula triggers (`=`, `+`, `-`, `@`), paginated applicant query.
  * Frontend: TPO drive applicants management view.

---

## 7. Golden Rules for Future Sessions

1. **Do not modify the handbook:** `PlacementDesk-30-Day-Implementation-Handbook.md` is the specification, not a scratchpad.
2. **Do not add unauthorized frameworks:** No microservices, Kafka, Redis, or Tailwind CSS unless explicitly authorized by the user.
3. **Do not overwrite uncommitted changes:** Always inspect `git status` first.
4. **Do not commit or push without explicit user authorization.**
