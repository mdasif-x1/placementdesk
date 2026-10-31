# PlacementDesk — SDE Architecture, System Design & Interview Pack

This document provides a comprehensive technical guide to the architectural decisions, system design tradeoffs, concurrency mechanisms, failure recovery patterns, and SDE interview talking points for **PlacementDesk**.

---

## Table of Contents
1. [Executive System Overview](#1-executive-system-overview)
2. [Core Architectural Decisions & Tradeoffs](#2-core-architectural-decisions--tradeoffs)
   - [2.1 Modular Monolith vs. Microservices](#21-modular-monolith-vs-microservices)
   - [2.2 RDBMS ACID Consistency vs. Polyglot Persistence](#22-rdbms-acid-consistency-vs-polyglot-persistence)
   - [2.3 Database-Backed Durable Queue vs. External Broker (Kafka / Redis)](#23-database-backed-durable-queue-vs-external-broker-kafka--redis)
   - [2.4 Server-Sent Events (SSE) with Fallback vs. WebSockets](#24-server-sent-events-sse-with-fallback-vs-websockets)
   - [2.5 Stateful HTTP-Only Sessions + CSRF vs. Stateless JWTs](#25-stateful-http-only-sessions--csrf-vs-stateless-jwts)
   - [2.6 Explainable Eligibility Rule Engine](#26-explainable-eligibility-rule-engine)
3. [Concurrency Deep-Dives & Race Condition Defenses](#3-concurrency-deep-dives--race-condition-defenses)
   - [3.1 Double-Application Prevention (Drive Registration)](#31-double-application-prevention-drive-registration)
   - [3.2 Interview Slot & Room Conflict Resolution](#32-interview-slot--room-conflict-resolution)
   - [3.3 Round Result Publication & Audited Correction](#33-round-result-publication--audited-correction)
   - [3.4 Placement Offer Lifecycle & Acceptance Concurrency](#34-placement-offer-lifecycle--acceptance-concurrency)
4. [Reliability, Operational Recovery & Change Management](#4-reliability-operational-recovery--change-management)
   - [4.1 Bounded At-Least-Once Background Job Runner](#41-bounded-at-least-once-background-job-runner)
   - [4.2 Non-Blocking Database Backup & Isolated Restore Rehearsal](#42-non-blocking-database-backup--isolated-restore-rehearsal)
   - [4.3 Dual-Tier Deployment Rollback & Expand-Migrate-Contract DDL](#43-dual-tier-deployment-rollback--expand-migrate-contract-ddl)
5. [Top SDE Behavioral & Technical Interview Talking Points (STAR Method)](#5-top-sde-behavioral--technical-interview-talking-points-star-method)
   - [Story 1: Designing Conflict-Safe Interview Scheduling](#story-1-designing-conflict-safe-interview-scheduling)
   - [Story 2: Eliminating Distributed System Overhead with DB-Backed Queues](#story-2-eliminating-distributed-system-overhead-with-db-backed-queues)
   - [Story 3: Defending Against Concurrent Result Publications & Double-Applies](#story-3-defending-against-concurrent-result-publications--double-applies)
   - [Story 4: Zero-Downtime Safe Database Migrations](#story-4-zero-downtime-safe-database-migrations)
6. [Core Code Pointers & Repository Map](#6-core-code-pointers--repository-map)

---

## 1. Executive System Overview

PlacementDesk is a single-institution placement operations platform built to eliminate fragile spreadsheets and uncoordinated email threads. It automates end-to-end recruitment drives: student profile verification, criteria-backed eligibility evaluation, atomic drive applications, round results publication with correction audits, multi-panel interview scheduling, live placement-day check-in boards, and offer lifecycle management.

### High-Level Architectural Diagram

```mermaid
flowchart TD
    subgraph Client["Client Tier (React 19 + Vite)"]
        UI_Student["Student Portal (Responsive UI)"]
        UI_TPO["TPO Mission Control (Board & Admin)"]
        LiveSSE["useLiveUpdates (SSE + Fallback Polling)"]
    end

    subgraph Security["Edge & Perimeter Security"]
        CORS["CORS & Origin Validation"]
        CookieFilter["CsrfCookieFilter (SPA Double-Submit)"]
        SessionAuth["Spring Security Session Auth (Role-Based)"]
    end

    subgraph Backend["Modular Monolith Backend (Spring Boot 4.1.1 / Java 21)"]
        subgraph DomainModules["Encapsulated Domain Modules"]
            Mod_Identity["identity (User, Role, Account State)"]
            Mod_Profile["studentProfile & academicRecord"]
            Mod_Drive["companyDrive & eligibility"]
            Mod_Rounds["roundResult & csvStaging"]
            Mod_Schedule["scheduling & placementDay"]
            Mod_Offer["offer (Issuance, Response, Revision)"]
        end

        subgraph InfrastructureKernel["Shared Kernel & Infrastructure"]
            JobQueue["JobQueueService (Transactional Enqueue)"]
            DurableRunner["DurableJobRunner (Leased Claim & Retry)"]
            AuditTrail["AuditLoggingService (Immutable Records)"]
        end
    end

    subgraph Persistence["Storage & Database Tier"]
        MySQL[("MySQL 8.4 LTS InnoDB (Flyway V1-V34)")]
        Supabase[("Supabase Private Bucket (Pre-Signed Resumes)")]
        Mailpit[("Local SMTP / Mailpit (Port 1025)")]
    end

    UI_Student --> Security
    UI_TPO --> Security
    Security --> DomainModules
    DomainModules --> JobQueue
    DomainModules --> MySQL
    JobQueue --> MySQL
    DurableRunner --> MySQL
    DurableRunner --> Mailpit
    Mod_Profile -.-> Supabase
    LiveSSE <== "text/event-stream" ==> Mod_Schedule
```

---

## 2. Core Architectural Decisions & Tradeoffs

### 2.1 Modular Monolith vs. Microservices
* **Decision**: Adopted a Modular Monolith architecture adhering to Spring Modulith domain boundary conventions, implemented as a single deployable artifact.
* **Why Chosen**:
  - **Single-College Scale**: A typical collegiate placement season involves ~2,000–10,000 students and ~100–300 companies. Microservices would introduce distributed transaction coordination (Saga/2PC), network latency, independent serialization overhead, and observability complexity without scalability benefits.
  - **ACID Transaction Guarantees**: Core workflows (e.g., publishing round results, reserving interview slots, transitioning offer states) require strict transactional consistency across related tables. Local in-process database transactions guarantee immediate consistency.
  - **Operational Simplicity**: A single container deployment (Render/Docker) with an attached MySQL instance minimizes infrastructure costs and eliminates cross-service deployment failures.
* **Tradeoff Mitigations**: Module decoupling is strictly enforced at the package and interface level (`identity`, `studentProfile`, `companyDrive`, `scheduling`, `offer`, `shared`). Modules communicate via public service interfaces rather than cross-entity JPA navigations.

### 2.2 RDBMS ACID Consistency vs. Polyglot Persistence
* **Decision**: MySQL 8.4 LTS InnoDB with Flyway versioned migrations (`V1` through `V34`).
* **Why Chosen**:
  - Relational schema enforcing foreign keys, table-level constraints, composite unique indexes (`uq_drive_application_student`, `uq_round_student`), and deterministic optimistic locking columns (`lock_version`).
  - Native JSON columns (`json`) used for semi-structured data like parsed skills sets and criteria rule definitions, balancing relational integrity with flexibility.
  - Proven concurrency capabilities: Row-level locking (`SELECT ... FOR UPDATE`), snapshot reads under `REPEATABLE READ`, and atomic update semantics.

### 2.3 Database-Backed Durable Queue vs. External Broker (Kafka / Redis)
* **Decision**: Implemented an in-database durable job queue (`email_jobs` table) processed by `DurableJobRunner` rather than deploying Apache Kafka, RabbitMQ, or Redis.
* **Why Chosen**:
  - **Dual-Write Problem Eliminated**: In traditional message broker architectures, saving a database entity and publishing an event to Kafka can fail halfway (entity saved, broker unavailable; or message published, database transaction rolled back).
  - **Transactional Enqueue (`enqueueAfterCommit`)**: Background jobs (notification emails, reminders, reconciliation tasks) are enqueued within the same database transaction or using Spring's `TransactionSynchronizationManager.afterCommit()`. If the business transaction fails, no phantom message is enqueued.
  - **Lease-Based Worker Coordination**: `DurableJobRunner` claims pending jobs using an atomic update with leasing (`locked_at`, `locked_until`). Crashed workers are automatically detected when `locked_until < NOW()`, re-enabling execution without distributed consensus engines.
  - **Zero Extra Infrastructure**: Eliminates external operational dependencies, connection pools, and broker maintenance.

### 2.4 Server-Sent Events (SSE) with Fallback vs. WebSockets
* **Decision**: Implemented `GET /api/tpo/placement-day/stream` using Server-Sent Events (`SseEmitter`), backed by an automatic polling fallback in the frontend `useLiveUpdates` hook.
* **Why Chosen**:
  - **Unidirectional Push Semantics**: The placement-day check-in board requires server-to-client broadcasts when candidates check in or move rooms. Clients do not need to stream high-frequency binary data upstream to the server.
  - **Standard HTTP Compatibility**: SSE runs over standard HTTP/1.1 and HTTP/2, passing effortlessly through enterprise campus proxies, firewalls, and CDN layers without WebSocket upgrade negotiation failures.
  - **Built-in Reconnection**: Browser native `EventSource` handles heartbeat pings and reconnects automatically with `Last-Event-ID` tracking.
  - **Resilient Fallback**: If SSE connections drop or fail due to network proxies, the frontend automatically falls back to jittered HTTP polling every 10 seconds.

### 2.5 Stateful HTTP-Only Sessions + CSRF vs. Stateless JWTs
* **Decision**: Implemented server-managed HTTP-only session cookies (`SESSION`) stored in MySQL via Spring Session JDBC, coupled with Double-Submit Cookie CSRF protection (`XSRF-TOKEN`).
* **Why Chosen**:
  - **Immediate Server-Side Revocation**: In campus placement operations, a TPO must be able to revoke a student's access instantly upon suspension or fraud detection. Stateless JWTs cannot be revoked before expiration without building a distributed blocklist (which reintroduces state).
  - **XSS Immunity for Credentials**: Session identifiers are marked `HttpOnly` and `SameSite=Lax`, making them inaccessible to malicious JavaScript or third-party script injection.
  - **CSRF Defense**: Mutation requests (`POST`, `PUT`, `DELETE`) require the `X-XSRF-TOKEN` request header, validated against the unguessable cookie token.

### 2.6 Explainable Eligibility Rule Engine
* **Decision**: PlacementDesk evaluates eligibility via a deterministic, explainable evaluation pipeline that yields discrete criteria tokens (CGPA threshold, active backlogs, batch year, branch list) rather than a black-box boolean flag.
* **Why Chosen**:
  - **Student Trust & Transparency**: When a student is ineligible for a premium campus drive, the system provides transparent rationale (e.g., *"Minimum CGPA 7.5 required; your verified CGPA is 7.2"* or *"Eligible branches: CSE, IT; your registered branch is ECE"*).
  - **Immutable Snapshots**: Company drive eligibility rules are snapshotted in `drive_criteria_snapshots` at the moment of drive publication. Subsequent edits to draft criteria cannot retroactively invalidate already-submitted applications.

---

## 3. Concurrency Deep-Dives & Race Condition Defenses

### 3.1 Double-Application Prevention (Drive Registration)
* **Problem**: A student opens two browser tabs or double-clicks "Apply" simultaneously, attempting to register twice for the same placement drive.
* **Defense Strategy**:
  1. **Application Layer**: `applicationRepository.existsByDrive_IdAndStudent_Id(driveId, studentId)` pre-check.
  2. **Database Constraint**: Composite unique constraint `uq_drive_application_student` on `(drive_id, student_id)`.
  3. **Immediate Flush**: `applicationRepository.saveAndFlush(...)` immediately flushes the insert, forcing MySQL to evaluate index constraints inside the transaction.
  4. **Exception Translation**: If a concurrent thread attempts duplicate insertion, Spring catches `DataIntegrityViolationException` and translates it into an HTTP 409 Conflict with an idempotent, user-friendly message.

### 3.2 Interview Slot & Room Conflict Resolution
* **Problem**: Two placement officers assign different candidates to the same interview panel or room at overlapping time slots.
* **Defense Strategy**:
  1. **Pessimistic Row Locking**: When allocating an interview slot, the repository executes:
     ```sql
     SELECT * FROM interview_slots 
     WHERE panel_id = :panelId AND start_time < :endTime AND end_time > :startTime 
     FOR UPDATE;
     ```
  2. **Overlap Validation**: The transaction verifies that zero active allocations exist within the candidate window.
  3. **Atomic Commit**: If conflicting allocations exist, the transaction aborts with `SchedulingConflictException` (mapped to HTTP 409 Conflict), preventing double-booking.

### 3.3 Round Result Publication & Audited Correction
* **Problem**: A TPO publishes results for an online test while an interviewer simultaneously corrects an evaluated score.
* **Defense Strategy**:
  1. **Publish State Guard**: Round publication requires an atomic state transition check:
     ```sql
     UPDATE drive_rounds SET results_published = 1, status = 'COMPLETED', updated_at = NOW() 
     WHERE id = :roundId AND results_published = 0;
     ```
  2. **Audited Correction Modal**: Once published, scores cannot be silently altered. Corrections require invoking `ResultCorrectionService.correctResult`, which writes an immutable audit record in `drive_round_audit_logs` specifying previous status, corrected status, rationale, and TPO user ID.

### 3.4 Placement Offer Lifecycle & Acceptance Concurrency
* **Problem**: A student accepts an offer at the exact second a TPO revises or withdraws it due to company package changes.
* **Defense Strategy**:
  1. **Optimistic Entity Versioning**: The `placement_offers` entity carries `@Version private Long lockVersion;`.
  2. **Atomic Invariant Check**: When accepting an offer, the query matches:
     ```sql
     UPDATE placement_offers SET status = 'ACCEPTED', updated_at = NOW(), lock_version = lock_version + 1
     WHERE id = :offerId AND lock_version = :expectedVersion AND status = 'OFFERED';
     ```
  3. **Stale State Defense**: If the TPO updated the offer (incrementing `lock_version`), the student's transaction aborts with `OptimisticLockException`, prompting the UI to reload fresh offer details.

---

## 4. Reliability, Operational Recovery & Change Management

### 4.1 Bounded At-Least-Once Background Job Runner
* **Leased Claim Protocol**:
  ```sql
  UPDATE email_jobs 
  SET locked_at = NOW(), locked_until = DATE_ADD(NOW(), INTERVAL 5 MINUTE), attempts = attempts + 1 
  WHERE status = 'PENDING' AND (locked_until IS NULL OR locked_until < NOW()) 
  LIMIT 10;
  ```
* **Attempt Budget & Backoff**: Maximum 3 attempts with bounded exponential backoff (`Math.pow(2, attempts) * 60` seconds). Exceeded attempts transition permanently to `FAILED` with recorded error stack trace, visible in the TPO Failed-Work Queue.
* **Zombie Reaper**: Any job whose worker crashed while processing (`locked_until < NOW()` and `status = 'PROCESSING'`) is automatically unlocked and re-queued by the background reaper loop.

### 4.2 Non-Blocking Database Backup & Isolated Restore Rehearsal
* **Consistent Hot Dumps**: `scripts/backup-db.ps1` executes `mysqldump` with `--single-transaction --quick --routines --triggers --hex-blob --no-tablespaces --default-character-set=utf8mb4`. This takes a point-in-time snapshot under MySQL InnoDB multi-version concurrency control (MVCC) without blocking incoming student applications or queries.
* **Protected Schema Guards**: `scripts/restore-db.ps1` enforces regex validation (`^[a-zA-Z0-9_]+$`), rejects system schemas (`mysql`, `information_schema`), permanently blocks active databases (`placementdesk`, `placementdesk_prod`), and restores only into isolated targets (e.g. `placementdesk_rehearsal`).
* **Post-Restore Suppression**: `scripts/post-restore-suppression.sql` atomically terminates orphaned worker leases and marks pending test notifications as suppressed to prevent duplicate emails upon rehearsal restore.

### 4.3 Dual-Tier Deployment Rollback & Expand-Migrate-Contract DDL
* **Instant Frontend Rollback**: Vercel CLI rollback (`vercel rollback [deployment-url]`) promotes previous immutable build artifacts in ~2 seconds with zero build delay.
* **Container Backend Rollback**: Render container deployment rolls back to previous Docker image in < 3 minutes.
* **Additive Expand-Migrate-Contract**: Database migrations never drop active columns in the same release as code changes. Step 1 adds nullable column (Expand), Step 2 migrates data, Step 3 removes deprecated column in subsequent release (Contract). This guarantees backward-compatibility if code is rolled back.

---

## 5. Top SDE Behavioral & Technical Interview Talking Points (STAR Method)

### Story 1: Designing Conflict-Safe Interview Scheduling
* **Situation**: Placement season involves hundreds of parallel interviews across 10+ company panels and limited campus rooms. TPOs regularly experienced scheduling overlaps and double-booked rooms when multiple coordinators operated simultaneously.
* **Task**: Design a concurrent scheduling engine that guarantees zero overlapping room or panel allocations while maintaining sub-50ms API response times.
* **Action**: Implemented pessimistic row-level locking (`SELECT ... FOR UPDATE`) scoped strictly to overlapping slot intervals, coupled with database composite constraints. Designed a deterministic slot proposal generator that pre-filters available room/panel matrices before acquiring locks.
* **Result**: Simulated 50 concurrent slot booking requests in automated integration tests (`SchedulingAllocationConcurrencyTest`), achieving 100% conflict prevention with zero race conditions.

### Story 2: Eliminating Distributed System Overhead with DB-Backed Queues
* **Situation**: The initial instinct for handling notification emails and background evaluations was to introduce Kafka and Redis. However, for a single-institution platform, running a separate message broker created operational complexity, deployment risk on free-tier cloud environments, and the classic distributed dual-write failure problem.
* **Task**: Build an ultra-reliable background job processing mechanism with zero external infrastructure dependencies.
* **Action**: Designed a relational leased-claim job queue (`email_jobs`) using Spring Data JPA. Leveraged transaction synchronization (`afterCommit`) to guarantee jobs are only persisted when business entities commit. Built an atomic leasing query with automatic expired-lease reaping to tolerate sudden worker crashes.
* **Result**: Eliminated the need for Kafka/Redis entirely, reduced cloud hosting footprint to a single container and database, and achieved 100% durable at-least-once delivery with bounded retries.

### Story 3: Defending Against Concurrent Result Publications & Double-Applies
* **Situation**: During high-volume drive openings, hundreds of students submit applications within the first 60 seconds. Simultaneously, TPOs upload and publish bulk round results via CSV.
* **Task**: Ensure students cannot submit duplicate applications and that round results cannot be partially published or corrupted by simultaneous edits.
* **Action**: Combined database unique constraints (`uq_drive_application_student`) with immediate repository flushing (`saveAndFlush`) and translated integrity exceptions to HTTP 409 Conflict. For results, designed an atomic publication state machine that validates candidates and transitions round status in a single isolated transaction.
* **Result**: Tested under concurrent JMeter and JUnit stress tests (`StudentApplicationConcurrencyTest`), resulting in exactly 1 valid application per candidate, 0 duplicate database rows, and idempotent HTTP responses.

### Story 4: Zero-Downtime Safe Database Migrations
* **Situation**: Traditional database alterations often lock entire tables or require deployment downtime, risking data corruption if a deployment needs to be rolled back.
* **Task**: Establish an automated database schema migration strategy that supports instant deployment rollback without data loss.
* **Action**: Enforced the Expand-Migrate-Contract pattern using Flyway (34 versioned migrations). Every migration is strictly additive—columns added with safe defaults or nullable types. Wrote an automated safety playbook enforcing that destructive DDL (drops, renames) is forbidden in release migrations.
* **Result**: Rehearsed clean rollbacks and forward-fixes locally. Verified that all 34 migrations execute in < 8 seconds from zero on fresh schemas with 100% reproducible success.

---

## 6. Core Code Pointers & Repository Map

| Area | Implementation File | Key Mechanism / Class |
| :--- | :--- | :--- |
| **Monolith Boundaries** | `backend/src/main/java/.../shared/config/SecurityConfig.java` | Session auth, CSRF repository, RBAC role boundaries |
| **Durable Job Queue** | `.../notification/service/JobQueueService.java` | `enqueueAfterCommit`, `DurableJobRunner` leased claim loop |
| **Eligibility Engine** | `.../companyDrive/service/DriveEligibilityService.java` | Explainable criteria token rule chain |
| **Application Concurrency** | `.../companyDrive/service/DriveApplicationService.java` | Duplicate prevention, `saveAndFlush`, HTTP 409 handling |
| **Interview Scheduling** | `.../scheduling/service/InterviewAllocationService.java` | Slot overlap detection, pessimistic locking |
| **Round Publication** | `.../companyDrive/service/RoundPublicationService.java` | Atomic publication transaction, state machine |
| **Live SSE Board** | `.../placementDay/controller/PlacementDayBoardController.java` | `SseEmitter` broadcast stream |
| **Frontend SSE Hook** | `frontend/src/hooks/useLiveUpdates.js` | EventSource connection with fallback polling |
| **Database Migrations** | `backend/src/main/resources/db/migration/` | Versioned Flyway migrations `V1__...` to `V34__...` |
| **Backup & Restore** | `scripts/backup-db.ps1`, `scripts/restore-db.ps1` | Non-blocking dumps, protected restore guards |
| **Safe Change Playbook** | `docs/safe-change-and-rollback-playbook.md` | Expand-Migrate-Contract, rollback decision matrix |

