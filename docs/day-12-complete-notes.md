# PlacementDesk — Day 12: Complete Implementation, Technical Architecture & Verification Notes
## Work Packages T23 (Durable Background Jobs) & T24 (Notifications and Announcements)

---

## 1. Executive Summary & Handbook Scope

On **Day 12**, PlacementDesk implemented two mission-critical, enterprise-grade capabilities specified in the authoritative implementation handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`, lines 744–796):
* **T23: Durable Background Jobs** — A database-backed, lease-based job queue built directly on MySQL 8.4 InnoDB with atomic claiming, crashed-worker lease recovery, bounded exponential backoff retry, non-transactional external I/O execution, and a failed-jobs administrative endpoint.
* **T24: In-App Notifications and Targeted Announcements** — A multi-audience communication subsystem supporting granular targeting (`ALL`, `BRANCH`, `BATCH`, `DRIVE`), lifecycle state isolation (`ACCEPTED -> DELIVERED -> READ -> ACKNOWLEDGED`), optional companion email dispatch via the durable queue, stale reminder suppression, and a responsive React Notification Center drawer.

---

## 2. Root-Cause Analysis & Fix for Empty Notifications UI

### 2.1 The Issue
When logging in as a student and opening the Notification Center drawer on the academic-corrections page, both tabs were empty:
- **Notifications (0)**
- **Announcements (0)**
- UI message: *"No notifications at this time."*

Browser network inspection revealed three concurrent requests:
1. `GET /api/notifications/unread-count` returning `{"unreadCount": 0}`
2. `GET /api/notifications?page=0&size=20` returning `{"content": [], "totalElements": 0, "totalPages": 0, "empty": true}`
3. `GET /api/notifications/announcements?page=0&size=20` returning `{"content": [], "totalElements": 0, "totalPages": 0, "empty": true}`

### 2.2 Root-Cause Diagnosis
1. **Expected Empty State in Fresh Database:** In a fresh development database, zero announcements have been created by a TPO (`SELECT count(*) FROM announcements;` returned `0`). In Day 12 design, student in-app notifications originate exclusively from TPO broadcast announcements. Because no announcement existed, returning an empty list (`content: []`) was technically the correct empty-state response of an unpopulated database, not a frontend render bug or mapping error.
2. **Defect in Audience Recipient Resolution (`NotificationAndAnnouncementService.java`):**
   Inspection of `resolveAudienceRecipients` revealed a latent bug that would prevent any student from ever receiving notifications in real runtime:
   ```java
   List<User> allStudents = userRepository.findAll().stream()
       .filter(u -> u.getRole() != null && "ROLE_STUDENT".equals(u.getRole().getName()))
       .toList();
   ```
   In the database (seeded by Flyway migration `V1__init_users_and_roles.sql`), `roles.name` is `'STUDENT'`, **not** `'ROLE_STUDENT'`. Spring Security prepends `"ROLE_"` for authorization authorities in `CustomUserDetailsService`, but on the JPA entity `user.getRole().getName()`, the value is `'STUDENT'`.
   As a result, `"ROLE_STUDENT".equals("STUDENT")` evaluated to `false` for every real database student, resulting in zero recipient notifications being generated when an announcement was broadcast.
   - **Fix:** Added `isStudentRole(String roleName)` helper accepting both `"STUDENT"` and `"ROLE_STUDENT"`.
3. **Jackson Primitive Deserialization on Missing Field (`CreateAnnouncementRequest.java`):**
   `sendCompanionEmail` was declared as a primitive `boolean`. When omitted in client payloads, Spring Boot's Jackson deserializer rejected requests with `400 Bad Request` (`FAIL_ON_NULL_FOR_PRIMITIVES`).
   - **Fix:** Changed type to `Boolean sendCompanionEmail` and implemented a record compact constructor normalizing `null` to `false`.
4. **Lombok `@NoArgsConstructor` Bytecode Incompatibility on Java 21:**
   Lombok's `@NoArgsConstructor` combined with explicit parameterized constructors produced empty method bodies (`Code: }`, length 0) under certain JDK 21 / Eclipse JDT incremental build environments (`java.lang.ClassFormatError: Invalid method Code length 0`).
   - **Fix:** Replaced `@NoArgsConstructor` with standard explicit `public ClassName() {}` constructors on `JobQueue`, `InAppNotification`, and `Announcement`. Confirmed via `javap` that standard javac produces proper `aload_0`, `invokespecial`, `return` opcodes without annotation processor bytecode rewriting.
5. **Cross-Student Unauthorized Notification Modification (`SecurityException` -> `AccessDeniedException`):**
   Attempting to mark read or acknowledge another student's notification previously threw `java.lang.SecurityException`. Because this unhandled runtime exception bypassed Spring Security and `GlobalExceptionHandler`, the servlet container returned `HTTP 500 Internal Server Error`.
   - **Fix:** Updated `NotificationAndAnnouncementService` to throw `org.springframework.security.access.AccessDeniedException`, and registered `AccessDeniedException` in `GlobalExceptionHandler` returning `HTTP 403 Forbidden`. Regression tests verify the target student's notification remains completely unchanged (`status='DELIVERED'`, `read_at=null`, `acknowledged_at=null`).

---

## 3. Architecture & Data Model

### 3.1 Flyway Migrations
* **`V19__create_job_queue_table.sql`**:
  - Table `job_queue` with columns: `id`, `job_type`, `payload`, `status`, `run_after`, `attempts`, `locked_until`, `locked_by`, `last_error`, `created_at`, `updated_at`.
  - Indexes:
    - `idx_job_queue_poll` on `(status, run_after, locked_until)`
    - `idx_job_queue_status_created` on `(status, created_at)`
* **`V20__create_notifications_and_announcements.sql`**:
  - Table `announcements` with columns: `id`, `title`, `message`, `target_audience`, `target_branch`, `target_batch`, `target_drive_id`, `created_by_user_id`, `created_at`, `updated_at`.
  - Table `in_app_notifications` with columns: `id`, `recipient_user_id`, `announcement_id`, `title`, `message`, `notification_type`, `status`, `read_at`, `acknowledged_at`, `created_at`, `updated_at`.
  - Indexes:
    - `idx_announcements_audience` on `target_audience`
    - `idx_announcements_created_at` on `created_at`
    - `idx_notifications_recipient_status` on `(recipient_user_id, status)`
    - `idx_notifications_recipient_created` on `(recipient_user_id, created_at)`

### 3.2 T23: Durable Job Queue Specifications
1. **Atomic Leased Claim:**
   `JobQueueRepository.claimJobForExecution()` executes an atomic conditional `UPDATE`:
   ```sql
   UPDATE job_queue
   SET status = 'RUNNING',
       attempts = attempts + 1,
       locked_until = :leaseUntil,
       locked_by = :workerId
   WHERE id = :id
     AND status IN ('PENDING', 'RUNNING')
     AND (locked_until IS NULL OR locked_until < :now)
     AND attempts < :maxAttempts
   ```
2. **Crashed-Worker Recovery (Reaper):**
   `JobQueueRepository.reapExpiredLeasesExceedingMaxAttempts()` transitions dead workers with expired leases directly to `FAILED` when `attempts >= maxAttempts`. If attempts remain, the lease expires and another worker claims the candidate row.
3. **Bounded Exponential Backoff:**
   Rescheduling uses `baseBackoffSeconds * 2^(attempts-1)`, capped at 900 seconds (15 minutes).
4. **Non-Transactional External I/O:**
   `DurableJobRunner` runs `handler.handle(job)` strictly **outside** any active database transaction, avoiding database connection starvation while awaiting SMTP or network I/O.
5. **Enqueue-After-Commit:**
   `JobQueueService.enqueueAfterCommit()` registers a Spring `TransactionSynchronization` to insert job rows only when the enclosing business transaction commits successfully.

### 3.3 T24: Notifications & Announcements Specifications
1. **Audience Targeting Rules:**
   - `ALL`: Broadcast to every student registered in the system.
   - `BRANCH`: Filtered against `StudentProfile.getBranch()`.
   - `BATCH`: Filtered against `StudentProfile.getBatch()`.
   - `DRIVE`: Filtered against `DriveApplicationRepository.findByDrive_IdAndStatusNot(driveId, "WITHDRAWN")`. Students with status `WITHDRAWN` or non-applicants are strictly excluded.
2. **Notification Lifecycle:**
   - `ACCEPTED`: Initial persisted state when created.
   - `DELIVERED`: Automatically updated when the student queries `/api/notifications`.
   - `READ`: Updated via `POST /api/notifications/{id}/read` (stamps `read_at`).
   - `ACKNOWLEDGED`: Updated via `POST /api/notifications/{id}/acknowledge` (stamps `acknowledged_at`).
   - Unread count reflects notifications where `status IN ('ACCEPTED', 'DELIVERED')`.

---

## 4. API Endpoints & Security Matrix

| Method | Endpoint | Authorized Roles | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/tpo/announcements` | `ROLE_TPO` | Broadcasts targeted announcement, generates in-app notifications, enqueues companion email if requested. |
| `GET` | `/api/tpo/announcements` | `ROLE_TPO` | Returns paginated historical broadcast announcements. |
| `GET` | `/api/tpo/jobs/failed` | `ROLE_TPO` | Returns paginated failed background jobs with diagnostic errors (sanitizing raw payload). |
| `GET` | `/api/notifications` | `ROLE_STUDENT` | Retrieves paginated notifications for current authenticated student (transitions `ACCEPTED -> DELIVERED`). |
| `GET` | `/api/notifications/unread-count` | `ROLE_STUDENT` | Returns count of notifications in `ACCEPTED` or `DELIVERED` status. |
| `GET` | `/api/notifications/announcements` | `ROLE_STUDENT` | Retrieves targeted announcements visible to current student. |
| `POST` | `/api/notifications/{id}/read` | `ROLE_STUDENT` | Marks notification as `READ` (verifies ownership; throws `AccessDeniedException` -> HTTP 403 Forbidden if another student's ID). |
| `POST` | `/api/notifications/{id}/acknowledge` | `ROLE_STUDENT` | Marks notification as `ACKNOWLEDGED` (verifies ownership; throws `AccessDeniedException` -> HTTP 403 Forbidden if another student's ID). |

---

## 5. UI Architecture & Components

1. **Student Notification Center Drawer (`frontend/src/components/NotificationCenter`):**
   - Opened via bell icon in `AppShell` (displays dynamic unread badge).
   - Dual-tab interface: **Notifications** (with Mark Read and Acknowledge buttons) and **Announcements** (with audience badge and creator attribution).
   - Automatically polls unread count and marks fetched notifications as `DELIVERED`.
2. **TPO Announcement Management Page (`frontend/src/routes/TpoAnnouncementsPage`):**
   - Accessible at protected route `/tpo/announcements` with dedicated sidebar navigation item in `AppShell` (`roles: ['TPO']`).
   - Creation form supports:
     - `title`: String (max 200 chars).
     - `targetAudience`: Dropdown (`ALL`, `BRANCH`, `BATCH`, `DRIVE`).
     - Conditional audience fields: `targetBranch` (with suggestions), `targetBatch` (e.g., `2025`), or `targetDriveId` (populated via active lifecycle drives).
     - `message`: Textarea.
     - `sendCompanionEmail`: Checkbox triggering durable background queue job.
   - History table/card list displaying past broadcast announcements with pagination.

---

## 6. Verification & Acceptance Test Results

### 6.1 Automated Test Suite
- **Backend Tests:** **145 tests passed, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESS`).
- **Day 12 Test Breakdown (42 tests):**
  - `JobQueueRepositoryTest`: 7 tests passed (leasing, attempts, expired lease reaping).
  - `DurableJobRunnerTest`: 5 tests passed (success, retry backoff, max attempts, non-transactional execution).
  - `HandlersTest`: 5 tests passed (email dispatch, active reminder, cancelled drive reminder suppression, stale deadline suppression, cleanup placeholder).
  - `JobQueueServiceTest`: 2 tests passed (enqueue after commit, rollback isolation).
  - `TpoJobAdminControllerTest`: 3 tests passed (TPO access, student 403, payload sanitization).
  - `TpoAnnouncementControllerTest`: 5 tests passed (TPO creation, TPO listing, Student 403, unauthenticated 403, validation).
  - `StudentNotificationControllerTest`: 5 tests passed (unread count, student list, TPO forbidden 403, unauthenticated 403, cross-student modify returns 403 Forbidden).
  - `NotificationAndAnnouncementServiceTest`: 10 tests passed (including unprefixed `STUDENT` role resolution and notification isolation regression assertions).

### 6.2 Frontend Lint & Build
- **OxLint:** 0 errors, 9 non-blocking warnings (consistent across project routes for fast-refresh exports and effects).
- **Vite Build:** 1,918 modules transformed into production assets in 725ms without errors.

### 6.3 Live Acceptance & Manual Verification
1. **User End-to-End Workflow:**
   - TPO logged in and published an announcement at `/tpo/announcements` with companion email enabled.
   - Student logged in and observed the announcement in the Notification Center drawer.
   - The companion email was verified received in local Mailpit at `http://localhost:8025/`.
   - *Important Distinction:* Local Mailpit verification proves internal transaction synchronization (`enqueueAfterCommit`), durable job runner polling, worker claiming, and local SMTP dispatch. It does **not** represent external internet SMTP delivery (Mailpit is a local test sink).
2. **Student Isolation & Tampering Protection:**
   - Unit and slice regression tests prove that attempting to modify another student's notification throws `AccessDeniedException` and returns HTTP 403 Forbidden, with the victim's notification remaining unmodified in state `DELIVERED` with null timestamps.

### 6.4 Browser QA Status: BLOCKED
- **Status:** **BLOCKED**
- **Exact Blocker Reason:** Automated browser execution via Playwright could not run because the Playwright driver binary download from Microsoft Azure CDN failed with HTTP 404 (`playwright-1.57.0-win32_x64.zip`).
- **Alternative:** Visual verification was performed manually on live running instances (Vite on `http://localhost:5173`, Spring Boot on `http://localhost:8081`).

---

## 7. Known Reliability Limitations & Dual-Write Analysis

In accordance with handbook guidelines, the following architectural trade-offs are explicitly documented:
1. **Dual-Write Vulnerability in Enqueue-After-Commit:**
   `JobQueueService.enqueueAfterCommit()` registers an `afterCommit()` callback. If the application server process crashes immediately after the primary MySQL database transaction commits but before the `afterCommit` insert into `job_queue` finishes executing, the announcement/business record exists in the database without an accompanying queue job.
2. **At-Least-Once Delivery & Potential Duplicate Emails:**
   `EmailJobHandler` dispatches SMTP emails non-transactionally over external network I/O. If the server crashes or network connectivity is interrupted immediately after the SMTP server accepts the email but before `DurableJobRunner` marks the job `COMPLETED` in MySQL, the lease will expire and the job will be reclaimed, resulting in a duplicate email delivery. External downstream handlers must be idempotent or accept at-least-once delivery semantics.
3. **Single-Node Scheduled Polling:**
   `DurableJobRunner` polls every 5 seconds (`app.jobs.poll-interval-ms:5000`). In high-throughput clusters, polling introduces latency up to 5 seconds.
