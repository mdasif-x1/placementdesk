# PlacementDesk Safe Post-Deployment Change and Rollback Playbook

**Status:** Approved Operational Runbook
**Target Environment:** Hosted Release Candidate (Render Backend, Vercel Frontend, MySQL 8.4 Managed Cloud Database)
**Authoritative Source:** PlacementDesk Architecture & Safe Change Specifications
**Last Updated:** October 30, 2026

---

## 1. Executive Summary & Architecture Context

PlacementDesk is a single-college placement management modular monolith operating across two split-tier cloud environments:

```
[Browser / Candidate & TPO]
       │
       ├───> [Vercel Global CDN Edge: placementdesk.vercel.app]
       │     - React 19 SPA static assets (`dist`)
       │     - Client-side routing rewritten via `frontend/vercel.json`
       │     - Public build-time environment variable: `VITE_API_BASE_URL`
       │
       └───> [Render Container Service: placementdesk-backend.onrender.com]
             - Java 21 Eclipse Temurin containerized Spring Boot 4.1.1 runtime
             - Tomcat binding to dynamic port `$PORT`
             - Externalized configuration via `application-prod.yml`
             │
             └───> [Managed Cloud MySQL 8.4 Datastore]
                   - Flyway versioned schema migrations (`V1` .. `V34+`)
                   - Distributed, restart-safe sessions (`SPRING_SESSION`)
                   - InnoDB transactional tables with foreign key integrity
```

Because frontend and backend deploy independently and may run different git commits concurrently during rolling updates or rollbacks, changes must adhere to strict **backward compatibility**, **additive schema evolution**, and **zero-downtime rollback protocols**.

---

## 2. End-to-End Change Lifecycle Workflow

Every production change—whether a bug fix, schema addition, operational tweak, or feature enhancement—must follow the structured six-phase pipeline:

```
[Issue / Ticket]
       │
       ▼
[Feature Branch] ──> `git checkout -b feature/<change-slug>`
       │
       ▼
[Additive Migration] ──> Flyway `V{N}__{description}.sql` (if schema needed)
       │
       ▼
[Automated Tests] ──> Backend verify (`mvn clean verify`) + Frontend test (`npm test`)
       │
       ▼
[Staged Deployment] ──> Deploy Backend (Render) -> Verify -> Deploy Frontend (Vercel)
       │
       ▼
[Post-Deploy Verification] ──> Health & Readiness probes, CSRF bootstrap, Smoke checks
```

### Phase 1: Issue Definition & Scope Boundary
1. Assign or record a specific tracking issue describing the user story or operational requirement.
2. Define explicit acceptance criteria, performance bounds, and rollback criteria before writing code.
3. Determine if the change requires database schema alterations, runtime environment variable additions, or client-side updates.

### Phase 2: Feature Branching & Development
1. Branch from the latest validated release branch (`main`):
   ```powershell
   git checkout -b feature/<slug>
   ```
2. Keep branches small, single-purpose, and reviewable. Never bundle schema migrations, refactoring, and unrelated UI changes into a single monolithic commit.
3. Respect existing project conventions:
   - Java package structure by feature module (`companyDrive`, `identity`, `scheduling`, `offer`, `dashboard`, `shared`).
   - Standard DTO validation and controller perimeter authorization (`@PreAuthorize`, `@Secured`, or URL matchers).
   - React functional components with clean hooks, accessible ARIA attributes, and semantic HTML.

### Phase 3: Additive Database Migrations (When Required)
1. Determine the next sequential Flyway version number:
   ```powershell
   # Inspect existing migrations to identify highest version V{N}
   Get-ChildItem backend/src/main/resources/db/migration/ -Name | Sort-Object
   ```
2. Author an additive, non-blocking Flyway SQL migration following MySQL 8.4 safety standards (detailed in Section 3).
3. Test migration locally against clean or seeded Docker containers:
   ```powershell
   docker exec <mysql-container-name> mysql -u<db-user> -p<db-password> placementdesk < backend/src/main/resources/db/migration/V{N}__{name}.sql
   ```

### Phase 4: Pre-Deployment Test Matrix
1. **Backend Test Suite:**
   ```powershell
   mvn -f backend/pom.xml clean verify
   ```
   Ensures all 420+ unit, integration, and security matrix tests pass cleanly (`BUILD SUCCESS`).
2. **Frontend Quality & Regression Gate:**
   ```powershell
   npm --prefix frontend test
   npm --prefix frontend run lint
   npm --prefix frontend run build
   ```
   Ensures all 70 component tests pass, oxlint checks return 0 errors, and Vite produces an optimized production bundle.
3. **Playwright E2E Verification (When UI routing or core user journeys are touched):**
   ```powershell
   npm --prefix frontend run test:e2e
   ```

### Phase 5: Phased Deployment Sequence
Always deploy in order of dependency:
1. **Step 5.1 — Backend Deployment (Render):**
   - Push backend commit to trigger Render Docker build.
   - On container boot, Spring Boot initializes and Flyway automatically applies pending migrations against MySQL before Tomcat binds to traffic.
   - Render polls `/actuator/health/readiness`. Traffic is only routed to the new container once Flyway finishes and health reports `UP`.
   - **Crucial Rule:** Because the old frontend is still live, the new backend *must remain 100% compatible with existing frontend API calls*.
2. **Step 5.2 — Post-Backend Smoke Check:**
   - Verify backend health and release metadata before updating the frontend (see Section 6).
3. **Step 5.3 — Frontend Deployment (Vercel):**
   - Trigger Vercel deployment of `frontend/`.
   - Vercel updates global edge CDN caches atomically.

### Phase 6: Post-Deployment Smoke Verification & Decision Gate
- Run post-deployment smoke runbook (Section 6).
- If verification passes: change is signed off as complete.
- If unexpected regressions occur: evaluate forward-fix vs. rollback protocol (Section 5).

---

## 3. Database Migration Safety & Backward Compatibility

### 3.1 The Golden Rule of Zero-Downtime Migrations
> **A database schema migration must NEVER break currently running code.**
> During deployment, container replacement, or emergency rollback, older application code and newer application code may access the database concurrently. Every migration must be **backward-compatible** with the application version currently running in production.

### 3.2 Safe Additive vs. Dangerous Destructive Migrations

| Change Type | Safety Classification | Protocol / Required Guardrail |
| :--- | :--- | :--- |
| **Add New Table** | SAFE | Create table with appropriate primary key, indexes, and InnoDB engine. Old code does not query it. |
| **Add Column (Nullable)** | SAFE | `ALTER TABLE tbl ADD COLUMN col VARCHAR(255) NULL;` |
| **Add Column (Default)** | SAFE | `ALTER TABLE tbl ADD COLUMN col INT NOT NULL DEFAULT 0;` (Instant DDL in MySQL 8.4) |
| **Add Non-Unique Index** | SAFE | `CREATE INDEX idx_name ON tbl(col);` (In-place index creation) |
| **Add Foreign Key** | CAUTION | Must verify all existing rows satisfy referential integrity before applying. |
| **Drop Column** | **DESTRUCTIVE** | **FORBIDDEN in single-step deploy.** Requires Expand-Contract cycle. |
| **Rename Column / Table** | **DESTRUCTIVE** | **FORBIDDEN in single-step deploy.** Breaks active `SELECT` and `INSERT` queries. |
| **Make Column NOT NULL** | **DESTRUCTIVE** | **FORBIDDEN without default/backfill.** Fails if old code inserts NULL. |
| **Shorten Column Length** | **DESTRUCTIVE** | Causes data truncation errors (`Data too long for column`). |

### 3.3 The Expand / Migrate / Contract Pattern

When a breaking schema alteration is unavoidable (e.g., renaming a column or replacing a schema concept), execute the change across three distinct release cycles:

```
[Release N: Expand]
  ├── Flyway: ADD COLUMN new_name (nullable or with safe default)
  ├── Application Code: Writes to BOTH old_name and new_name; reads from old_name
  └── Safe Rollback: Yes (old code ignores new_name)

[Release N+1: Migrate & Transition]
  ├── Data Job: Backfill historical rows from old_name to new_name
  ├── Application Code: Reads from new_name; continues writing to both
  └── Safe Rollback: Yes (old columns still exist and are updated)

[Release N+2: Contract]
  ├── Application Code: Writes and reads ONLY new_name
  ├── Verification: Monitor production traffic to ensure 0 queries reference old_name
  └── Flyway: DROP COLUMN old_name (now safe because no active code touches it)
```

### 3.4 MySQL 8.4 Instant DDL & Locking Considerations
PlacementDesk runs on MySQL 8.4 with InnoDB. Take advantage of MySQL's online DDL capabilities:
- **Instant Operations (`ALGORITHM=INSTANT`):**
  - Adding a column at the end of a table.
  - Adding or dropping a virtual column.
  - Setting or dropping a column default.
  - These operations complete in milliseconds without taking metadata locks or copying table data.
- **Operations Requiring Caution:**
  - Adding unique constraints or foreign keys requires scanning rows and acquiring brief exclusive table metadata locks (`MDL`).
  - Heavy DDL should be executed during low-traffic maintenance windows.

### 3.5 Handling Failed Migrations in Production

If a Flyway migration fails mid-execution during a deployment, follow this disciplined, step-by-step recovery runbook:

1. **Halt Deployment & Isolate Traffic:**
   - Stop further automated deployment attempts or container restarts immediately. Do not push new commits or re-run the build pipeline until the failure is diagnosed.
2. **Inspect Flyway Migration History:**
   - Query lyway_schema_history to inspect the failing migration rank, version, execution time, and status:
     `sql
     SELECT installed_rank, version, description, execution_time, success
     FROM flyway_schema_history
     ORDER BY installed_rank DESC LIMIT 3;
     `
   - *Note:* The lyway_schema_history table records migration execution metadata only. It does not reflect the physical database schema or verify whether partial DDL was applied to physical tables.
3. **Inspect Actual MySQL Physical Schema State:**
   - Query information_schema (tables, columns, indexes, constraints) or execute SHOW CREATE TABLE <table_name> to verify the exact physical database structure and determine which objects were created or modified before the migration failed.
4. **Analyze Non-Transactional Partial DDL Commit:**
   - In MySQL 8.4, DDL statements cause an **implicit commit** and are non-transactional. If a migration script contains multiple DDL statements (e.g., creating Table A, adding Column B, adding Index C) and statement 3 fails, statements 1 and 2 **remain committed**. The physical schema is left in a hybrid state that cannot be rolled back automatically by Flyway or the database engine.
5. **Capture & Verify Point-in-Time Database Backup:**
   - Before executing any repair command, manual schema adjustment, or metadata deletion, capture an immediate point-in-time database snapshot using scripts/backup-db.ps1 and verify that the backup artifact is complete and valid. Never attempt schema recovery without a verified backup.
6. **Select the Appropriate Recovery Strategy:**
   - **Path A (Preferred — Additive Forward-Fix):**
     If the partially applied DDL is harmless, non-blocking, and backward-compatible (e.g., Table A was created, but Index C failed due to naming or syntax), leave the partial physical schema in place. Author a new additive forward-fix migration script (V{N+1}__...sql) that applies the missing objects or fixes, allowing Flyway to migrate forward cleanly.
   - **Path B (Manual Physical Schema Alignment + Controlled Metadata Repair):**
     If the failed migration left the database in an inconsistent or invalid state that requires remediation:
     - An operator or DBA must manually reconcile and align the physical MySQL schema to the intended baseline state (e.g., dropping partially created structures or reverting altered columns).
     - **CRITICAL NOTE ON lyway repair:** Running lyway repair **only updates Flyway's internal metadata history, removes failed migration records, and realigns checksums. It does NOT repair, roll back, or touch physical database tables, columns, or indexes.** Physical schema alignment must always be performed and verified independently by an operator.
     - **CRITICAL NOTE ON DELETE FROM flyway_schema_history:** Manually deleting records from lyway_schema_history (e.g., DELETE FROM flyway_schema_history WHERE version = 'XX' AND success = 0;) is an **exceptional, high-risk operational intervention**. It **only resets Flyway's internal tracking record** and does **not** undo or roll back any physical schema modifications that were implicitly committed. It must never be executed without prior verified physical schema reconciliation and backup verification.
7. **Verify Schema & Migration Consistency Before Resuming:**
   - Verify that lyway_schema_history reflects a clean, consistent state (success = 1 for all active ranks).
   - Verify that physical schema objects in MySQL match the expected Flyway migration state.
   - Boot the application in a staging or rehearsal environment targeting a clone of the repaired database.
   - Resume standard phased deployment only after health readiness probes return UP.

---

## 4. Runtime Configuration & Secrets Management

PlacementDesk strictly follows 12-factor configuration principles:

### 4.1 Configuration vs. Secrets Separation

| Class | Definition | Placement | Examples |
| :--- | :--- | :--- | :--- |
| **Backend Secret** | Credentials, API tokens, cryptographic keys | Render Environment Variables (Encrypted at rest) | `SPRING_DATASOURCE_PASSWORD`, `SPRING_MAIL_PASSWORD`, `PLACEMENTDESK_STORAGE_SUPABASE_SERVICE_ROLE_KEY` |
| **Backend Config** | Environment tuning, endpoints, timeouts | `application-prod.yml` or Render Environment | `SPRING_PROFILES_ACTIVE=prod`, `SPRING_DATASOURCE_URL`, `PLACEMENTDESK_CORS_ALLOWED_ORIGINS` |
| **Frontend Public Config** | Client-facing public API URLs | Vercel Environment Variables (`VITE_*`) | `VITE_API_BASE_URL=https://placementdesk-backend.onrender.com` |

### 4.2 Security Boundaries & Non-Negotiables
1. **No Secrets in Git:** `.env`, `.env.local`, credentials, and private keys are barred by `.gitignore`. Check staged diffs with `git diff --cached` before committing.
2. **No Backend Secrets in Frontend Bundles:** Any variable prefixed with `VITE_` is compiled into static JavaScript bundles downloaded by all browser visitors. **NEVER** prefix database passwords, secret keys, or service credentials with `VITE_`.
3. **No Secrets in Actuator or Logs:**
   - `management.info.env.enabled` is explicitly kept `false` to prevent dumping environment variables via `/actuator/info`.
   - Logging levels for Spring Security and database drivers are maintained at `INFO` (not `DEBUG` or `TRACE`) to prevent printing query parameters or authorization tokens.
4. **Mandatory Startup Validation:**
   - The backend validates critical database connections on startup. If `SPRING_DATASOURCE_URL` or `SPRING_DATASOURCE_PASSWORD` are absent or invalid, Spring Boot exits immediately (`ExitCode: 1`), preventing the application from running in an insecure or broken state.

### 4.3 Secret Rotation Runbook
When rotating a production secret (e.g., database password or SMTP token):
1. **Database Password Rotation:**
   - Create a secondary database user with identical privileges or update the existing user's password in MySQL.
   - Update `SPRING_DATASOURCE_PASSWORD` in the Render dashboard.
   - Trigger a rolling restart on Render. Render maintains traffic on the existing container until the new container connects successfully with the new password.
2. **Storage Key Rotation:**
   - Update `PLACEMENTDESK_STORAGE_SUPABASE_SERVICE_ROLE_KEY` in Render environment settings.
   - Restart backend service.

---

## 5. Rollback Strategy & Practical Commands

When a deployment causes production regression, choose the appropriate rollback strategy:

```
                  ┌───────────────────────────────┐
                  │ Regression Detected in Prod?  │
                  └───────────────┬───────────────┘
                                  │
         ┌────────────────────────┴────────────────────────┐
         ▼                                                 ▼
[Frontend UI Regression]                        [Backend Logic Regression]
  - Issue isolated to client                      - Server exceptions, 500s,
  - Instant Vercel Rollback                       - High latency, crash loop
  - Command: Instant Promotion                    - Roll back Render Docker Image
                                                           │
                                                           ▼
                                         ┌───────────────────────────────────┐
                                         │ Did release include DB migration? │
                                         └─────────────────┬─────────────────┘
                                                           │
                                  ┌────────────────────────┴────────────────────────┐
                                  ▼                                                 ▼
                         [No Schema Migration]                             [Additive DB Migration]
                           - Roll back Render container                      - Roll back Render container safely!
                           - 100% safe & instant                             - Old code ignores additive columns
                                                                             - DO NOT reverse Flyway migrations
```

### 5.1 Frontend Rollback (Vercel)
Vercel keeps immutable, versioned build artifacts for every deployment.
- **Via Vercel Dashboard:**
  1. Navigate to the PlacementDesk project dashboard -> **Deployments**.
  2. Locate the previous healthy deployment (e.g., `Deploy #142 - 2 hours ago`).
  3. Click **...** (three dots) -> **Promote to Production** (or **Instant Rollback**).
  4. Global edge routing switches instantaneously (~2 seconds).
- **Via Vercel CLI (Optional):**
  ```bash
  vercel rollback [deployment-id-or-url]
  ```

### 5.2 Backend Rollback (Render)
- **Via Render Dashboard:**
  1. Open Web Service `placementdesk-backend` -> **Events** / **Deploys**.
  2. Select the previous stable deploy.
  3. Click **Rollback to this deploy**.
  4. Render spins up a container from the previous immutable Docker image and redirects incoming traffic once `/actuator/health/readiness` reports `UP`.

### 5.3 Why We Do NOT Blindly Reverse Database Migrations
> **WARNING:** Never run `DROP TABLE` or manually revert a Flyway migration on an active production database during an incident unless strictly necessary and backed by an audited, tested script.
- **Data Loss Risk:** Reversing a migration drops newly created columns or tables that may already contain user data written during the incident window.
- **Zero-Downtime Design:** Because migrations follow Section 3 (additive only), rolling back the backend application to version $V_N$ works seamlessly against the expanded schema $V_{N+1}$. Version $V_N$ simply does not select or insert the new columns.
- **Forward-Fix Principle:** If a schema migration contained an incorrect index or non-breaking flaw, roll back the application code if needed, and apply a forward-fix migration (`V{N+1}__fix_...sql`) in the subsequent change cycle.

### 5.4 Decision Matrix: Forward-Fix vs. Immediate Rollback

| Scenario | Severity | Recommended Action | Typical Resolution Time |
| :--- | :--- | :--- | :--- |
| Minor UI alignment or label typo | Low | Forward-fix via standard PR and deploy | 15–30 minutes |
| Transient third-party API timeout (SMTP/Storage) | Low | Forward-fix retry logic or check external provider | 15 minutes |
| Crash loop on backend startup (missing env var) | Critical | Immediate rollback or inject missing env var | < 2 minutes |
| Application HTTP 500 error on core student flow | Critical | Immediate backend container rollback | < 3 minutes |
| Corrupt or blocking database migration | Blocker | Revert app code, stop traffic, execute emergency recovery runbook | Incident Team |

---

## 6. Post-Deployment Verification & Smoke Check Runbook

Immediately following any production deployment or rollback, verify the deployment using this ordered operational checklist:

### 6.1 Automated HTTP Smoke Checks

```powershell
# 1. Backend Liveness Probe
curl -i -X GET "https://placementdesk-backend.onrender.com/actuator/health/liveness"
# Expected: HTTP 200 OK | {"status":"UP"}

# 2. Backend Readiness Probe (Verifies DB connection pool and Flyway)
curl -i -X GET "https://placementdesk-backend.onrender.com/actuator/health/readiness"
# Expected: HTTP 200 OK | {"status":"UP"}

# 3. Application Version & Release Metadata Check
curl -i -X GET "https://placementdesk-backend.onrender.com/actuator/info"
# Expected: HTTP 200 OK | {"app":{"name":"placementdesk-backend","version":"...","status":"RUNNING"}}

# 4. CSRF Bootstrap Endpoint Check
curl -i -X GET "https://placementdesk-backend.onrender.com/api/auth/csrf"
# Expected: HTTP 200 OK | Header: Set-Cookie: XSRF-TOKEN=...; SameSite=None; Secure

# 5. Frontend Root & Single-Page Application Deep Link
curl -i -X GET "https://placementdesk.vercel.app/student"
# Expected: HTTP 200 OK | HTML document with <div id="root"> (Vercel rewrite rule verified)
```

### 6.2 Manual End-to-End Sanity Checks (Browser)
1. **Authentication Flow:**
   - Log in as `tpo1@college.edu` / `<demo-tpo-password>`.
   - Confirm successful login, redirect to `/tpo`, and receipt of `SESSION` cookie with `SameSite=None; Secure`.
2. **Mutating Action (CSRF Check):**
   - Perform an action (e.g., filter drives, view participant list, or trigger queue refresh).
   - Verify network inspector shows `X-XSRF-TOKEN` header attached and status HTTP 200.
3. **Student Portal Check:**
   - Log in as candidate `student1@college.edu`.
   - Verify `/student` loads candidate profile, eligible drives, and schedule board without errors.

---

## 7. Demo Change Walkthrough: Operational Release Metadata Enhancement

To prove and validate this safe change process without disrupting active college placement features, we execute a minimal, meaningful, and backward-compatible demo change.

### 7.1 Scope of the Demo Change
- **Objective:** Enable structured operational version visibility via Spring Boot's `/actuator/info` endpoint for deployment verification and rollback monitoring.
- **Affected Files:**
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/shared/config/ReleaseInfoContributor.java` (New Bean implementing Spring Boot `InfoContributor`)
  - `backend/src/test/java/com/placementdesk/placementdesk_backend/security/SecurityAuthorizationMatrixTest.java` (Added verification test)
- **Database Schema Impact:** **None.** Zero database alterations required; 100% backward-compatible.
- **Backward Compatibility:** Completely non-breaking. Anonymous callers and health monitoring agents querying `/actuator/info` receive structured operational JSON instead of an empty payload `{}`.
- **Verification Strategy:** Tested via Maven JUnit integration test suite (`SecurityAuthorizationMatrixTest`) and verified locally.
- **Rollback Strategy:** If rolled back, removing the bean restores the default empty response without affecting any security filters or business APIs.

This walk-through demonstrates the complete change cycle from issue scoping to automated testing, post-deployment verification readiness, and zero-downtime rollback guarantees.
