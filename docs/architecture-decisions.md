# PlacementDesk — Architecture Decisions Index

**Project:** PlacementDesk (Single-College Placement Management System)<br/>
**Authoritative Reference:** `docs/PlacementDesk-30-Day-Implementation-Handbook.md`<br/>
**Last Updated:** October 17, 2026<br/>

---

## 1. Decision Status Summary

In strict accordance with project rules, only decisions supported by an existing approved record or explicit user approval are classified as **ACCEPTED**. Architectural mechanisms established in code without an approved ADR document are classified as **IMPLEMENTATION OBSERVATION (PROPOSED FOR FORMAL ADR)**.

| ADR / Record ID | Title | Status | Primary Work Packages | Governing File / Documentation |
|---|---|---|---|---|
| **ADR 0001** | Modular Monolith Architecture | **ACCEPTED** | T01, T02 | [`docs/adr/0001-architecture.md`](file:///c:/Users/MD%20ASIF/Projects/placementdesk/docs/adr/0001-architecture.md) |
| **OBS-0002** | Spring Session JDBC for Stateful Auth & Revocation | **IMPLEMENTATION OBSERVATION** *(Proposed)* | T08, T09, T10 | `backend/src/main/resources/db/migration/V4__add_spring_session_tables.sql` |
| **OBS-0003** | Private Cloud Storage (Supabase) with Pre-Signed URLs | **IMPLEMENTATION OBSERVATION** *(Proposed)* | T14 | `backend/src/main/java/com/placementdesk/placementdesk_backend/studentResume/storage/SupabaseStorageClient.java` |
| **OBS-0004** | Immutable Relational Decision Snapshots | **IMPLEMENTATION OBSERVATION** *(Proposed)* | T12, T13, T17, T20 | `DriveCriteriaSnapshot.java`, `VerifiedAcademicSnapshot.java`, `V15`, `V16`, `V17` |
| **OBS-0005** | Database-Backed Durable Job Queue (No Kafka/Redis) | **IMPLEMENTATION OBSERVATION** *(Proposed)* | T10, T23 | `backend/src/main/resources/db/migration/V7__add_email_jobs.sql` |

---

## 2. Accepted Architecture Decision Records

### [ADR 0001: Modular Monolith Architecture](file:///c:/Users/MD%20ASIF/Projects/placementdesk/docs/adr/0001-architecture.md)
* **Status:** `ACCEPTED`
* **Date:** 2026-09-15
* **Context:**
  PlacementDesk handles tightly coupled, highly transactional placement workflows (applications, criteria evaluation, interview scheduling, offer releases) for a single college institution. Distributed systems (microservices, Kafka, Redis) introduce operational and distributed transaction overhead without justification at this scale.
* **Decision:**
  Build PlacementDesk as a single Spring Boot application using Spring Modulith-style package boundaries (`identity`, `studentProfile`, `academicVerification`, `studentResume`, `companyDrive`, `notification`, `shared`). Each module owns its domain entities and repositories without network hops.
* **Consequences:**
  * ACID consistency guaranteed across critical writes in a single relational database (MySQL 8.4).
  * Simplified local development and single-container cloud deployment.
  * Cross-module boundaries must be enforced via discipline and code reviews rather than physical network boundaries.

---

## 3. Implementation Observations & Proposed Future ADRs

The following technical patterns exist in the repository codebase. They are recorded here as factual architectural observations and candidate decisions for future formal ADR approval:

### OBS-0002: Spring Session JDBC with Active Session Revocation
* **Status:** `PROPOSED / IMPLEMENTATION OBSERVATION`
* **Evidence in Codebase:**
  * Migration: `backend/src/main/resources/db/migration/V4__add_spring_session_tables.sql`
  * Configuration: `application.yml` (`spring.session.store-type: jdbc`)
  * Service: `backend/src/main/java/com/placementdesk/placementdesk_backend/identity/service/SessionRevocationService.java`
* **Rationale:**
  Provides secure, server-side session persistence. Enables immediate, reliable invalidation of active student sessions when a TPO deactivates an account or when a password is reset.
* **Consequences:**
  * Avoids JWT token revocation complexity / blacklisting infrastructure.
  * Adds minor database read overhead on session-authenticated requests.

### OBS-0003: Private Resume Storage via Supabase Signed URLs
* **Status:** `PROPOSED / IMPLEMENTATION OBSERVATION`
* **Evidence in Codebase:**
  * Migration: `backend/src/main/resources/db/migration/V11__create_student_resume_tables.sql`
  * Client: `backend/src/main/java/com/placementdesk/placementdesk_backend/studentResume/storage/SupabaseStorageClient.java`
  * Runbook: `docs/resume-storage-reconciliation.md`
* **Rationale:**
  Resumes contain sensitive student personal information and must never be stored in public buckets. Supabase S3-compatible private object storage stores immutable files keyed by UUID, while MySQL maintains metadata, checksums, and active version pointers. Download access is gated by backend-generated time-limited signed URLs (TTL 300s).
* **Consequences:**
  * Keeps MySQL database size small.
  * Requires a periodic reconciliation job (planned in Day 24) to handle orphan files or broken references.

### OBS-0004: Immutable Multi-Version Decision Snapshots
* **Status:** `PROPOSED / IMPLEMENTATION OBSERVATION`
* **Evidence in Codebase:**
  * Academic: `academic_records` -> `verified_academic_snapshots` (V9, V10)
  * Drive Criteria: `drive_drafts` -> `drive_criteria_snapshots` (V15)
  * Application: `drive_applications` (V16, V17) referencing frozen criteria, academic versions, and active resume version snapshot
* **Rationale:**
  In a placement system, eligibility disputes, criteria adjustments, and post-submission profile updates cannot silently rewrite past decisions. Every critical write references an immutable snapshot version rather than a mutable parent record.
* **Consequences:**
  * Eliminates historical data drift and race conditions during eligibility evaluation.
  * Requires explicit version increment flows when TPO extends deadlines or updates criteria.

### OBS-0005: Database-Backed Durable Background Job Queue
* **Status:** `ADOPTED / EXPANDED IN DAY 12`
* **Evidence in Codebase:**
  * Migrations: `V7__add_email_jobs.sql`, `V19__create_job_queue_table.sql`
  * Package: `com.placementdesk.placementdesk_backend.notification`
* **Rationale:**
  External network calls (email delivery via SMTP, reminders, external webhooks) must not execute inside held relational database transactions. In Day 12, the architecture expanded from the specialized `email_jobs` table into a generic durable database queue (`job_queue`) handling `EMAIL`, `REMINDER`, and placeholder `CLEANUP` tasks without adding external brokers (Kafka/RabbitMQ/Redis).
* **Key Mechanics:**
  * **Atomic Leased Claim:** Workers select candidate job IDs without loading long payloads, then atomically acquire execution leases using conditional updates (`UPDATE job_queue SET status='RUNNING', attempts=attempts+1, locked_until=?, locked_by=? WHERE id=? AND status IN ('PENDING', 'RUNNING') AND attempts < maxAttempts`).
  * **Attempt-Budget Invariant:** Jobs never exceed configured maximum attempts (default 5). Crashed workers on final attempts are reaped directly to `FAILED` without re-execution.
  * **Exponential Backoff:** Non-final failures reschedule with capped exponential backoff (`run_after = now + min(cap, initial * 2^(attempts-1))`).
  * **Stale Worker Protection:** Completion and failure transitions verify `locked_by` token ownership, ensuring stale workers cannot overwrite jobs reclaimed by newer leaseholders.
  * **Enqueue-After-Commit:** Jobs triggered by business mutations are enqueued via Spring `TransactionSynchronizationManager.registerSynchronization` inside `afterCommit()` callback. Note dual-write trade-off: if the database becomes unreachable between business transaction commit and enqueue, the job may be lost; however, this guarantees no phantom background side effects occur if the business transaction rolls back.
  * **SMTP Delivery Semantics:** Email delivery is at-least-once. If a worker sends an SMTP message but crashes before committing the `COMPLETED` status update, a subsequent leaseholder may retry and deliver a duplicate email.

### OBS-0006: In-App Notification and Targeted Announcement System
* **Status:** `ADOPTED (DAY 12)`
* **Evidence in Codebase:**
  * Migration: `V20__create_notifications_and_announcements.sql`
  * Repositories: `InAppNotificationRepository`, `AnnouncementRepository`
  * Service: `NotificationAndAnnouncementService`
* **Rationale:**
  Students require real-time visibility into drive updates, application status changes, and administrative broadcasts directly within the application shell.
* **Key Mechanics:**
  * **Lifecycle Segregation:** Notification status transitions follow `ACCEPTED -> DELIVERED -> READ -> ACKNOWLEDGED`. Viewing a notification in the notification center marks it `READ` but preserves the un-acknowledged state until explicit user interaction occurs.
  * **Server-Side Audience Isolation:** Announcements support `ALL`, `BRANCH`, `BATCH`, and `DRIVE` targeting. Filtering is enforced at the database and query layer via JPQL join predicates against verified student profile data and drive applications; students outside the target audience cannot query or receive notifications.
  * **Cross-User Protection:** Mutation queries for `markAsRead` and `markAsAcknowledged` enforce `recipient.id = :recipientId` at the database level, preventing identifier tampering.
  * **Stale Reminder Suppression:** Background reminder jobs re-evaluate drive status and application deadlines from the database at execution time, automatically suppressing reminders for cancelled or expired drives.

