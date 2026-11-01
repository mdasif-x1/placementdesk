# PlacementDesk — Testing Guidelines & Professional Naming Standards

## 1. Permanent File Naming Standards

To ensure long-term code maintainability, clear ownership, and reliable test runner discovery, all test files across the repository must follow domain-based, responsibility-aligned naming conventions.

### Core Rules

1. **No Day-Number-Based Filenames:**
   - **Never** name a permanent source or test file after an implementation day (e.g., `day17ModalsLifecycle.test.mjs`, `day18SchedulingLifecycle.test.mjs`, `day19SchedulingQueueProposal.test.mjs`).
   - Sprints, days, and milestones are temporal planning increments; test files persist throughout the application lifecycle.
   - Day-specific completion notes are the **only** exception and must remain strictly local, documented as `docs/day-*-complete-notes.md`, and Git-ignored.

2. **Domain- and Responsibility-Based Names:**
   - Name files after the domain, component, service, or user-journey responsibility being verified.
   - Names must be descriptive, concise, and immediately communicate what capability or failure mode is covered.
   - Do not rename files merely to sound abstract if the new name becomes less descriptive.

3. **Framework-Conventional Suffixes & Casing:**
   - **Frontend (Node/React):** Use lowercase kebab-case with `.test.mjs` suffix.
     - *Examples:* `scheduling-resource-lifecycle.test.mjs`, `scheduling-queue-proposal.test.mjs`, `result-reconciliation-modals.test.mjs`, `publication-modal-lifecycle.test.mjs`.
   - **Backend (Spring Boot/JUnit 5):** Use PascalCase with standard `*Test.java` or `*IntegrationTest.java` suffix.
     - *Examples:* `SchedulingResourceServiceTest.java`, `DeterministicScheduleProposalServiceTest.java`, `SchedulingAllocationConcurrencyTest.java`, `TpoAllocationControllerIntegrationTest.java`.

---

## 2. Test File Inventory & Conventions

### Frontend Component & Lifecycle Tests (`frontend/test/`)

| File Name | Responsibility / Scope |
|---|---|
| `scheduling-resource-lifecycle.test.mjs` | TPO Scheduling layout, campus timezone indicator, tab navigation, panels, rooms, and interviewer availability. |
| `scheduling-queue-proposal.test.mjs` | Candidate Scheduling Queue table, deterministic proposal generation modal, proposal review table, and draft version badges. |
| `result-reconciliation-modals.test.mjs` | Result correction modal (reversals, scores, audit trail) and TPO review queue modal (scans, discrepancy alerts). |
| `publication-modal-lifecycle.test.mjs` | Round publication preview modal metrics, error banners, submission lockout, and idempotent click prevention. |

### Test Helpers & Shared Mocks (`frontend/test/helpers/`)

- Helper files, mock modules, and test fixtures must be kept clearly separated from test specs.
- Shared mocks reside in `frontend/test/helpers/` (e.g., `mockAuthApi.mjs`).
- **Never inline fragile mock module definitions** within individual test files. Shared mock helpers guarantee that when production components import new API functions, existing sibling test files remain stable and resilient.

---

## 3. Test Execution Commands

### Frontend

Standard test command configured in `frontend/package.json`:

```bash
cd frontend
npm test
```

Run an individual test suite directly:

```bash
cd frontend
node --test test/scheduling-queue-proposal.test.mjs
```

### Backend

Execute the full backend test suite:

```bash
cd backend
mvn test
```

Execute a targeted backend test class:

```bash
cd backend
mvn test -Dtest=DeterministicScheduleProposalServiceTest
```

---

## 4. Test Isolation & Environment Best Practices

1. **Vite/OXC SSR Component Transformation:**
   - Frontend tests use Node's native test runner (`node:test`, `node:assert/strict`) and compile React JSX components via Vite's `transformWithOxc`.
   - CSS imports are stubbed out during test transformation to prevent Node ESM extension errors.
   - `import.meta.env` dependencies are intercepted by redirecting `../api/authApi` imports to `../helpers/mockAuthApi.mjs`.

2. **Clean Cache Management:**
   - Ephemeral compilation caches (e.g., `test/.test-cache*`) must be cleaned up in `after()` test hooks and are strictly excluded via `.gitignore`.
