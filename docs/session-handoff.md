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

### A. Completed and Reconciled Scope (Days 1 through 9)
All tasks scheduled for Days 1 through 9 (Tasks T01 through T18) have been audited against the handbook, reconciled, remediated, and verified with automated test suites and production builds:
* **Day 1 (T01, T02):** Scope freeze, modular monolith ADR, workspace bootstrap.
* **Day 2 (T03, T04):** MySQL 8.4 Docker Compose setup, Flyway V1–V3 migrations, JPA BaseEntity auditing, responsive frontend AppShell.
* **Day 3 (T05, T06):** CI GitHub Action workflow, Spring Boot Actuator health endpoints, OpenAPI swagger-ui docs, Docker Compose local dev stack.
* **Day 4 (T07, T08):** Student registration with validation, BCrypt hashing, Spring Session JDBC (V4), session auth endpoints (`/login`, `/logout`, `/me`), frontend protected routes.
* **Day 5 (T09, T10):** Out-of-band profile-controlled TPO bootstrap, TPO student admin queue, student account approval/deactivation with audit logs (V5) and session revocation, SHA-256 password reset tokens (V6, V7).
* **Day 6 (T11, T12):** Student profile onboarding with completeness checklist (V8), academic verification workflow (V9) with TPO approval queue and immutable verified snapshots.
* **Day 7 (T13, T14):** Student academic correction requests (V10) with version incrementing snapshots on TPO approval, versioned private resume storage (V11) via Supabase signed URLs.
* **Day 8 (T15, T16):** Profile experience sections (V12) with projects, internships, certifications, skills, student dashboard completeness calculation, TPO 360-degree student view, company management (V13), drive draft creation (V14) with criteria validation.
* **Day 9 (T17, T18):** Audited drive lifecycle management (V15) with criteria snapshot freezing on publish, mandatory audit reasons for close/cancel, and explainable eligibility engine with preview API.

Detailed task-by-task evidence is maintained in `docs/day-1-to-9-audit-reconciliation.md`.

### B. Strict Freeze: Day 10 and Later Tasks
* **Status:** **STRICT IMPLEMENTATION FREEZE**.
* **Rule:** Day 10 tasks (T19 Student Drive Discovery, T20 Atomic Drive Applications) were **NOT authorized** for implementation during the Day 1–9 audit and remediation assignment.
* **Existing Uncommitted Day 10 Changes:**
  The working tree contains 6 pre-existing modified files from earlier Day 10 T19 exploration. These files are preserved exactly as found:
  1. `backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/controller/DriveEligibilityController.java`
  2. `backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/repository/DriveDraftRepository.java`
  3. `backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/StudentDriveListingService.java`
  4. `frontend/src/api/authApi.js`
  5. `frontend/src/routes/StudentDrivesPage.css`
  6. `frontend/src/routes/StudentDrivesPage.jsx`
* **Instruction:** Do **NOT** discard, reset, or overwrite these files. When Day 10 implementation is authorized in a future session, review and resume from this foundation.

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
| Current State | `docs/current-state.md` | Accurate status of all completed days, test results, and known boundaries. |
| Implementation Ledger | `docs/implementation-ledger.md` | Master status and evidence ledger for all 60 work packages (T01–T60). |
| Rolling Implementation Audit | `docs/implementation-audit.md` | Rolling audit and remediation log tracking defects, fixes, and test evidence across milestones. |
| Architecture Decisions Index | `docs/architecture-decisions.md` | Consolidated ADR index linking to ADR 0001 and proposed architectural patterns. |
| Manual Operations Runbook | `docs/manual-operations.md` | Runbook for Docker Compose, Mailpit, TpoBootstrapRunner, and Supabase setup. |
| Day 1–9 Reconciliation Matrix | `docs/day-1-to-9-audit-reconciliation.md` | Detailed mapping of T01–T18 requirements against files, migrations, and tests (staged initial audit). |
| API Contracts | `docs/api-contracts.md` | Complete reference for all Day 1–9 REST endpoints, request/response bodies, and HTTP codes. |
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
*Current Result:* `BUILD SUCCESS`, 59 tests run, 0 failures, 0 errors.

### Frontend Checks
```powershell
cd c:\Users\MD ASIF\Projects\placementdesk\frontend
# Run linter
npm run lint

# Run production build
npm run build
```
*Current Result:* Build succeeds in ~1.2s (1,910 modules). Lint reports 0 errors and 8 known pre-existing warnings (fast-refresh exports and effect setStates).

### Repository Integrity Checks
```powershell
cd c:\Users\MD ASIF\Projects\placementdesk
git status
git diff --check
```

---

## 6. Next Authorized Task (Day 10)

When explicit authorization is given to proceed to Day 10, the developer or assistant should implement:

### Task T19: Student Drive Discovery
* **Handbook Reference:** Section "Day 10 — Student Drive Discovery and Atomic Drive Applications", Task T19.
* **Goal:** Allow authenticated students to browse published placement drives with clear eligibility badges (Eligible / Not Eligible / Reason Code) and live countdown clocks.
* **Key Components:**
  * Backend: `StudentDriveListingService`, `DriveEligibilityController` (`GET /api/student/drives`).
  * Frontend: `StudentDrivesPage.jsx`, `StudentDrivesPage.css`.

### Task T20: Atomic Drive Applications
* **Handbook Reference:** Task T20.
* **Goal:** Enable eligible students to apply for published drives before deadlines.
* **Key Components:**
  * Database: Flyway `V16__create_drive_applications.sql`.
  * Backend: `DriveApplicationService`, atomic transaction with snapshot of student profile, academic record, and active resume. Prevent duplicate submissions.
  * Audit: Application status tracking (APPLIED, SHORTLISTED, REJECTED, OFFERED).

---

## 7. Golden Rules for Future Sessions

1. **Do not modify the handbook:** `PlacementDesk-30-Day-Implementation-Handbook.md` is the specification, not a scratchpad.
2. **Do not add unauthorized frameworks:** No microservices, Kafka, Redis, or Tailwind CSS unless explicitly authorized by the user.
3. **Do not overwrite uncommitted changes:** Always inspect `git status` first.
4. **Do not commit or push without explicit user authorization.**
