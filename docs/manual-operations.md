# PlacementDesk — Manual Operations & Infrastructure Runbook

**Project:** PlacementDesk<br/>
**Authoritative Reference:** `docs/PlacementDesk-30-Day-Implementation-Handbook.md`<br/>
**Last Updated:** October 17, 2026<br/>

---

## 1. Overview & Verification Status Categories

In accordance with project continuity rules, every operational procedure in this document is explicitly classified into one of three statuses:
* **DOCUMENTED_INSTRUCTION:** Fully defined in code/configuration; repeatable instructions provided.
* **USER_CONFIRMED_COMPLETION:** Confirmed as executed in the past by user/environment history.
* **UNVERIFIED_ACTION:** Configured in application, but requires runtime execution or environment verification by the operator.

---

## 2. Local Infrastructure Stack (Docker Compose)

### MySQL 8.4 Database Container
* **Operational Status:** `DOCUMENTED_INSTRUCTION` (Confirmed working in local dev)
* **Configuration:** Defined in [`docker-compose.yml`](../docker-compose.yml).
* **Port Mapping:** Host port `3307` -> Container port `3306` (Port 3307 was intentionally chosen to avoid collision with any default local MySQL service).
* **Database Name:** `placementdesk`
* **Default Local Credentials:**
  * User: `placementdesk`
  * Password: `${DB_PASSWORD:placementdesk_local}`
  * Root Password: `root_local_only`
* **Execution Command:**
  ```powershell
  docker compose up -d db
  ```
* **Healthcheck:** Automated `mysqladmin ping` every 10s.

### Mailpit Local Email Sink
* **Operational Status:** `DOCUMENTED_INSTRUCTION`
* **Configuration:** Defined in [`docker-compose.yml`](../docker-compose.yml).
* **Ports:**
  * SMTP Server: `1025` (Receives outgoing emails from Spring Mail without internet access)
  * Web UI Dashboard: `http://localhost:8025` (Used to inspect password reset and notification emails)
* **Execution Command:**
  ```powershell
  docker compose up -d mailpit
  ```

---

## 3. TPO Account Bootstrap Procedure

* **Operational Status:** `DOCUMENTED_INSTRUCTION` / `UNVERIFIED_ACTION`
* **Governing Class:** [`TpoBootstrapRunner.java`](../backend/src/main/java/com/placementdesk/placementdesk_backend/identity/bootstrap/TpoBootstrapRunner.java)
* **Architecture Rule:** In accordance with Day 5 / Task T09, there is **no public TPO signup endpoint**. Initial TPO accounts must be provisioned out-of-band using the dedicated Spring profile.
* **Requirements:**
  1. Profile `bootstrap-tpo` must be activated.
  2. Environment variable `PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL` must be set to a valid email address.
  3. Environment variable `PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD` must be set to a secure string with at least 12 characters.
* **Execution Command (Local PowerShell):**
  ```powershell
  $env:PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL = "admin.tpo@college.edu"
  $env:PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD = "StrongSecurePassword123!"
  .\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local,bootstrap-tpo
  ```
* **Behavior:**
  * Idempotent: If a user with the specified email already exists, it verifies the `ROLE_TPO` role association without creating duplicate accounts.
  * Account State: Newly provisioned TPO users are automatically set to `AccountState.APPROVED`.

---

## 4. Supabase Private Resume Storage Setup

* **Operational Status:** `UNVERIFIED_ACTION` (Mocked in test profile; real cloud bucket required for production/staging)
* **Governing Class:** [`SupabaseStorageProperties.java`](../backend/src/main/java/com/placementdesk/placementdesk_backend/studentResume/config/SupabaseStorageProperties.java)
* **Configuration Keys:** `placementdesk.storage.supabase.*`
* **Manual Setup Steps in Supabase Dashboard:**
  1. Log in to Supabase Console and create a Storage bucket named `student-resumes`.
  2. Set bucket privacy to **Private** (Public access disabled).
  3. Retrieve the Project URL and Service Role Key (secret key) from Project Settings -> API.
  4. Export the required environment variables:
     * `PLACEMENTDESK_STORAGE_SUPABASE_URL`
     * `PLACEMENTDESK_STORAGE_SUPABASE_SERVICE_ROLE_KEY`
     * `PLACEMENTDESK_STORAGE_SUPABASE_BUCKET` (default: `student-resumes`)
* **Test Isolation:**
  * When running `.\mvnw.cmd test`, `application-test.yml` automatically supplies dummy values (`https://example.supabase.co`, dummy key, `test-resumes`), ensuring tests remain hermetic and do not require internet access or real Supabase keys.

---

## 5. Daily Verification & Quality Gates

* **Operational Status:** `USER_CONFIRMED_COMPLETION` (Executed and verified in Day 12 session)

### Backend Test Gate
```powershell
cd c:\Users\MD ASIF\Projects\placementdesk\backend
mvn test
```
*Expected Result:* `BUILD SUCCESS` (128 tests run, 0 failures, 0 errors, 0 skipped).

### Frontend Lint Gate
```powershell
cd c:\Users\MD ASIF\Projects\placementdesk\frontend
npm run lint
```
*Expected Result:* 0 errors, 8 pre-existing warnings (preserved).

### Frontend Production Build Gate
```powershell
cd c:\Users\MD ASIF\Projects\placementdesk\frontend
npm run build
```
*Expected Result:* `vite build` succeeds in ~650ms (1,916 modules transformed).

---

## 6. Durable Background Jobs Configuration & Operational Runbook

* **Operational Status:** `DOCUMENTED_INSTRUCTION`
* **Configuration Properties (`application.properties` / defaults):**
  * `placementdesk.jobs.polling-interval-ms`: `5000` (Worker queue polling interval in ms)
  * `placementdesk.jobs.lease-duration-seconds`: `300` (Duration before an active worker lease expires)
  * `placementdesk.jobs.max-attempts`: `5` (Maximum retry attempts before a job transitions permanently to `FAILED`)
  * `placementdesk.jobs.batch-size`: `10` (Maximum candidate jobs polled per cycle)
  * `placementdesk.jobs.initial-backoff-seconds`: `30` (Base backoff duration for exponential retry calculation)
  * `placementdesk.jobs.max-backoff-seconds`: `1800` (Cap on exponential retry backoff)
* **Testing Generic Background Emails locally:**
  * When running with Mailpit (`docker compose up -d mailpit`), background email jobs dispatched by announcement creation or application events will deliver to Mailpit SMTP (`localhost:1025`) and can be visually verified at `http://localhost:8025`.
* **Failed Jobs Dashboard:**
  * TPOs can inspect failing jobs at `GET /api/tpo/jobs/failed`. Payloads and secrets are suppressed for security; diagnostics (`last_error`, `attempts`, `run_after`) are provided.

