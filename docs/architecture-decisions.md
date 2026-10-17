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
* **Status:** `PROPOSED / IMPLEMENTATION OBSERVATION`
* **Evidence in Codebase:**
  * Migration: `backend/src/main/resources/db/migration/V7__add_email_jobs.sql`
* **Rationale:**
  External network calls (email delivery via SMTP / Brevo, future notifications) must not execute inside held relational database transactions. A durable MySQL table `email_jobs` enqueues jobs transactionally and processes them asynchronously with retry counters.
* **Consequences:**
  * Zero external message broker dependency (no RabbitMQ/Kafka/Redis required).
  * Job polling must be structured to avoid high lock contention.
