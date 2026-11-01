# PlacementDesk Concurrency & Failure Recovery Reasoning

This document provides formal reasoning on transaction boundaries, concurrency protections, crash windows, and failure recovery across PlacementDesk's four critical operational workflows:
1. **Drive Application Submission (`Apply`)**
2. **Drive Round Result Publication (`Publish`)**
3. **Interview Slot Allocation (`Schedule`)**
4. **Placement Offer Release & Response (`Offer`)**

---

## 1. Architectural Foundations

PlacementDesk enforces consistency using three decoupled layers:
1. **RDBMS ACID Transactions:** Atomicity and isolation across immediate database entities (`@Transactional`, pessimistic row-locks `SELECT ... FOR UPDATE`, and optimistic entity versioning `@Version`).
2. **Durable Asynchronous Job Queue:** Background side effects (such as transactional emails, reminders, and cleanup) are enqueued using `JobQueueService.enqueueAfterCommit`. This ensures background operations only run *after* the core business transaction has committed successfully.
3. **Bounded At-Least-Once Job Execution:** `DurableJobRunner` processes background jobs with atomic leased claims (`claimJobForExecution`), attempt-budget invariant enforcement (`maxAttempts`), bounded exponential backoff, and crashed-worker reaping.

---

## 2. Workflow 1: Drive Application Submission (`Apply`)

### 2.1 Specification & Flow
* **User Action:** Student clicks "Apply" on a published campus drive.
* **Controller:** `POST /api/student/drives/{driveId}/applications` (`DriveEligibilityController.applyToDrive`)
* **Service:** `DriveApplicationService.apply(Long driveId, String studentEmail)`
* **Transaction Boundary:** Method-level `@Transactional` on `DriveApplicationService.apply`.
* **Database Writes:**
  - `drive_applications` (insert with status `SUBMITTED`, `criteria_version`, `academic_version`, `resume_version_id`).
  - `drive_application_audit_logs` (insert with event `APPLIED`, actor `student`).
* **Concurrency Defense:**
  - Unique database constraint: `CONSTRAINT uq_drive_application_student UNIQUE (drive_id, student_id)`.
  - Application check: `applicationRepository.existsByDrive_IdAndStudent_Id(driveId, student.getId())`.
  - Immediate persistence check: `applicationRepository.saveAndFlush(application)`.
  - Exception translation: `GlobalExceptionHandler` and `DriveApplicationService` catch `DataIntegrityViolationException` / `IllegalStateException` and return HTTP 409 Conflict.
* **External Side Effects:** None in the core transaction.

### 2.2 Crash-Window & Failure Analysis

```mermaid
sequenceDiagram
    autonumber
    actor Student
    participant API as DriveEligibilityController
    participant Service as DriveApplicationService
    participant DB as MySQL Database

    Student->>API: POST /api/student/drives/{driveId}/applications
    API->>Service: apply(driveId, studentEmail)
    Note over Service: [Crash Window 1: Pre-Commit Crash]
    Service->>DB: INSERT into drive_applications & audit_logs (saveAndFlush)
    alt Constraint Violated (Concurrent Race)
        DB-->>Service: DataIntegrityViolationException (uq_drive_application_student)
        Service-->>API: Conflict (409)
        API-->>Student: 409 Conflict ("You have already applied")
    else Success
        DB-->>Service: Persisted
        Note over Service: [Crash Window 2: Commit Window]
        Service-->>API: 200 OK (DriveApplicationResponse)
        API-->>Student: 200 OK
    end
```

| Failure Point | Failure Mode / Crash Event | System State After Failure | User-Visible Outcome | Recovery / Retry Safety |
|:---|:---|:---|:---|:---|
| **Crash Window 1**<br/>*(Before DB commit)* | JVM crash, power loss, or database connection drop before transaction commits. | Database rolls back completely. 0 records in `drive_applications` or `drive_application_audit_logs`. | Request fails with connection reset / 502/503. | **Safe to retry.** Re-submitting the application will evaluate eligibility afresh and insert cleanly. |
| **Crash Window 2**<br/>*(Concurrent Race)* | Two simultaneous requests for same student and drive pass the `exists` check concurrently. | Exactly 1 transaction successfully commits. The competing transaction trips `uq_drive_application_student` on `saveAndFlush`. | Winning request receives 200 OK. Losing request receives 409 Conflict. | **Naturally idempotent.** No duplicate rows possible. Database state remains 100% consistent. |
| **Crash Window 3**<br/>*(Post-Commit Network Loss)* | Transaction committed to DB, but HTTP response packet dropped before reaching client. | Application record is committed (`SUBMITTED`). Audit log exists. | Client sees timeout or network error. | **Safe to retry.** Subsequent application attempt will immediately hit `existsByDrive_IdAndStudent_Id` (or DB constraint) and return 409 Conflict ("You have already applied"). Safe-read query `GET /api/student/applications` confirms application status. |

---

## 3. Workflow 2: Drive Round Result Publication (`Publish`)

### 3.1 Specification & Flow
* **User Action:** TPO Coordinator clicks "Publish Results" for a completed evaluation round.
* **Controller:** `POST /api/tpo/drives/{driveId}/rounds/{roundId}/publish` (`TpoDriveRoundController.publishResults`)
* **Service:** `DriveRoundService.publishRoundResults(Long driveId, Long roundId, String tpoEmail)`
* **Transaction Boundary:** Method-level `@Transactional` on `DriveRoundService`.
* **Database Writes:**
  - `drive_rounds`: Updates `results_published = true`, `status = 'COMPLETED'`, `published_at = now()`, increments `version`.
  - `drive_round_audit_logs`: Inserts `RESULTS_PUBLISHED` audit log.
  - `drive_applications`: Updates candidate statuses (`QUALIFIED` -> `SHORTLISTED`, `REJECTED` -> `REJECTED`).
  - `drive_application_audit_logs`: Inserts `STATUS_CHANGE` audit log per candidate.
* **Concurrency Defense:**
  - Entity Optimistic Locking: `@Version private Long version;` on `DriveRound`.
  - State Check: `if (round.isResultsPublished()) throw new IllegalStateException(...)`.
  - Exception Translation: `ObjectOptimisticLockingFailureException` translated to HTTP 409 Conflict via `GlobalExceptionHandler`.
* **Background Jobs:**
  - Candidate email notifications scheduled via `jobQueueService.enqueueAfterCommit("EMAIL", payload, Instant.now())`.

### 3.2 Crash-Window & Failure Analysis

```mermaid
sequenceDiagram
    autonumber
    actor TPO as TPO Coordinator
    participant Service as DriveRoundService
    participant DB as MySQL Database
    participant Queue as JobQueue (Durable)
    participant Worker as DurableJobRunner

    TPO->>Service: POST /api/tpo/drives/{id}/rounds/{id}/publish
    Service->>DB: UPDATE drive_rounds SET version=version+1, status='COMPLETED'
    alt Concurrent Conflict
        DB-->>Service: OptimisticLockException (version mismatch)
        Service-->>TPO: 409 Conflict ("Concurrent modification detected")
    else Success
        Service->>DB: UPDATE drive_applications & INSERT audit logs
        Service->>Queue: Register enqueueAfterCommit(EMAIL notifications)
        DB-->>Service: COMMIT TRANSACTION
        Note over Service,Queue: [Crash Window 4: Post-Commit Hook Execution]
        Service->>Queue: Flush enqueued jobs to job_queue table
        Service-->>TPO: 200 OK (DriveRoundResponse)
        Note over Worker: [Crash Window 5: Asynchronous Worker Execution]
        Worker->>Queue: Claim job & send email
    end
```

| Failure Point | Failure Mode / Crash Event | System State After Failure | User-Visible Outcome | Recovery / Retry Safety |
|:---|:---|:---|:---|:---|
| **Crash Window 1**<br/>*(Pre-Commit Crash)* | Server crashes while iterating candidate results. | Entire transaction rolls back. Round remains unpublished (`results_published = false`, `version` unchanged). Applications unchanged. | 500 error or connection dropped. | **Safe to retry.** TPO can safely re-click publish. No partial writes persist. |
| **Crash Window 2**<br/>*(Concurrent TPO Click)* | Two TPOs click publish at the same instant. | One transaction commits and increments `version` from 0 to 1. The other transaction encounters version conflict and rolls back. | Winner gets 200 OK. Loser gets 409 Conflict. | **Idempotent.** Only one winner commits. Results and applications updated exactly once. |
| **Crash Window 3**<br/>*(Post-Commit Hook Failure)* | Transaction commits, but server crashes during `TransactionSynchronization.afterCommit` before inserting into `job_queue`. | Round and application statuses are **committed and valid**. Some or all email notifications were not written to `job_queue`. | TPO receives timeout, but data is committed. | **Recovery:** Round state is valid. Missing notifications can be identified by comparing `drive_round_results` against `job_queue` records and re-enqueued via admin job without re-running publication. |
| **Crash Window 4**<br/>*(Background Worker Crash)* | Email jobs are safely in `job_queue`. While worker sends email, SMTP server fails or worker JVM crashes. | **Committed business data is unaffected.** Job in `job_queue` is rescheduled with exponential backoff or reaped after lease expiration. | Student notification is delayed, but applicant status remains correct in database. | **Worker resumes automatically.** `DurableJobRunner` retries with backoff up to `maxAttempts=5`. Failed job does **NOT** roll back the round publication. |

---

## 4. Workflow 3: Interview Slot Allocation (`Schedule`)

### 4.1 Specification & Flow
* **User Action:** TPO Coordinator or Placement Team schedules an interview for a student in a room with a panel member.
* **Controller:** `POST /api/tpo/scheduling/allocations` (`SchedulingAllocationController.createAllocation`)
* **Service:** `SchedulingAllocationService.allocate(CreateAllocationRequest request, String tpoEmail)`
* **Transaction Boundary:** Method-level `@Transactional` on `SchedulingAllocationService.allocate`.
* **Database Writes:**
  - `interview_allocations` (insert allocation).
  - `interview_availability_slots` (marks slot claimed).
* **Concurrency Defense:**
  - Pessimistic Row Locking: `InterviewRoomRepository.findByIdForUpdate(roomId)` and `InterviewPanelMemberRepository.findByIdForUpdate(memberId)`.
  - Overlap Verification: Slot conflict detection query under active row lock.
  - Exception Translation: `SchedulingConflictException` and `PessimisticLockingFailureException` return HTTP 409 Conflict.

### 4.2 Crash-Window & Failure Analysis

| Failure Point | Failure Mode / Crash Event | System State After Failure | User-Visible Outcome | Recovery / Retry Safety |
|:---|:---|:---|:---|:---|
| **Contention Race** | Two coordinators allocate the same room or same interviewer for overlapping 30-minute intervals. | `findByIdForUpdate` forces thread serialization. The first transaction acquires lock, verifies slot availability, inserts allocation, and commits. The second transaction unblocks, checks availability, detects the existing allocation, and throws `SchedulingConflictException`. | Winner receives 201 Created. Loser receives 409 Conflict with `conflictType: "ROOM_BUSY"` or `"MEMBER_BUSY"`. | **Zero double-booking.** Pessimistic locks prevent dirty reads or non-repeatable reads. |
| **Pessimistic Lock Timeout** | High database lock contention exceeds database wait timeout. | Lock wait fails with `PessimisticLockingFailureException`. Transaction rolls back. | Loser receives 409 Conflict ("Resource is currently being scheduled... Please retry"). | **Safe to retry.** User can re-attempt allocation. |
| **Worker JVM Crash** | Server terminates midway through allocation. | Row locks are automatically released by the RDBMS when the JDBC connection drops. Transaction rolls back. | Client receives 502/503. | **Safe to retry.** Room and slot remain free. |

---

## 5. Workflow 4: Placement Offer Release & Acceptance (`Offer`)

### 5.1 Specification & Flow
* **User Action:** TPO releases job offer; Student accepts or rejects offer.
* **Service:** `PlacementOfferService.releaseOffer` and `PlacementOfferService.respondToOffer`
* **Transaction Boundary:** Method-level `@Transactional`.
* **Database Writes:**
  - `placement_offers` (`status` transitions: `PENDING` -> `ACCEPTED` / `REJECTED`).
  - `student_profiles` (`placement_status` updated to `PLACED`).
  - `placement_offer_audit_logs` (logs transition).
* **Concurrency Defense:**
  - Unique constraint: `CONSTRAINT uq_placement_offer_student_drive UNIQUE (student_id, drive_id)`.
  - Single-active-acceptance policy: Checked under transaction isolation.
  - Background notification: Queued via `jobQueueService.enqueueAfterCommit`.

### 5.2 Crash-Window & Failure Analysis

| Failure Point | Failure Mode / Crash Event | System State After Failure | User-Visible Outcome | Recovery / Retry Safety |
|:---|:---|:---|:---|:---|
| **Concurrent Duplicate Offer** | Coordinator double-clicks release offer or multiple coordinators release offer for same drive & student. | Database unique constraint `uq_placement_offer_student_drive` rejects duplicate insert. | Winner gets 201 Created. Loser gets 409 Conflict. | **Guaranteed single offer per drive.** No duplicate offers persisted. |
| **Concurrent Double Acceptance** | Student accepts two competing offers from different browser tabs simultaneously. | First transaction commits status `ACCEPTED` and updates student profile `placement_status = PLACED`. The second transaction checks student's active acceptance count and throws `IllegalStateException`. | First acceptance succeeds (200 OK). Second attempt fails with 409 Conflict. | **Single active offer invariant preserved.** No student can hold conflicting accepted offers. |
| **Post-Acceptance Email Failure** | Offer accepted; congratulations email fails in `DurableJobRunner`. | Offer status `ACCEPTED` is **fully committed**. Email job in `job_queue` transitions to `FAILED` after 5 attempts. | Student sees accepted status on dashboard. Email delivery failure logged. | **Idempotent.** Offer status is authoritative in the database; UI reflects accepted state regardless of email delivery. |

---

## 6. Summary of Concurrency & Durability Guarantees

```
+--------------------------+------------------------------+---------------------------+------------------------+
| Workflow                 | Immediate Concurrency Guard  | Database Hard Constraint  | Background Job Failure |
+--------------------------+------------------------------+---------------------------+------------------------+
| 1. Apply                 | existsByDrive_IdAndStudent_Id| uq_drive_application_...  | No jobs in core flow   |
| 2. Result Publish        | @Version Optimistic Lock     | drive_rounds.version      | Does NOT rollback pub  |
| 3. Schedule Allocation   | findByIdForUpdate (Pessimistic)| uq_alloc_room_time / slot | Does NOT rollback alloc|
| 4. Placement Offer       | Policy check in service      | uq_placement_offer_...    | Does NOT rollback offer|
+--------------------------+------------------------------+---------------------------+------------------------+
```
