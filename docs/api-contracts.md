# PlacementDesk — API Contracts (Days 1–10)

**Specification:** PlacementDesk Single-College Placement Monolith<br/>
**Authoritative Reference:** `docs/PlacementDesk-30-Day-Implementation-Handbook.md`<br/>
**Current State:** Verified through Day 10<br/>

---

## 1. Authentication & Session Management (Days 4–5)

### `POST /api/auth/register`
* **Role:** Public
* **Description:** Registers a new student account in `PENDING_APPROVAL` status.
* **Request Body:**
  ```json
  {
    "fullName": "Student Name",
    "email": "student@example.com",
    "password": "Password123!",
    "rollNumber": "21CS001",
    "branch": "CSE",
    "batch": "2025"
  }
  ```
* **Success:** `200 OK`
* **Validation:** All fields required, valid email, password min 8 characters, unique email and rollNumber.

### `POST /api/auth/login`
* **Role:** Public
* **Description:** Authenticates user via Spring Security and creates a Spring Session JDBC session.
* **Request Body:**
  ```json
  {
    "email": "user@example.com",
    "password": "Password123!"
  }
  ```
* **Success:** `200 OK`
  ```json
  {
    "email": "user@example.com",
    "role": "STUDENT",
    "accountState": "APPROVED"
  }
  ```
* **Errors:** `401 Unauthorized` (`{"error": "Invalid email or password"}`)

### `POST /api/auth/logout`
* **Role:** Authenticated
* **Description:** Invalidates the current session and clears SecurityContext.
* **Success:** `200 OK` (`{"message": "Logged out successfully"}`)

### `GET /api/auth/me`
* **Role:** Authenticated
* **Description:** Returns the currently authenticated user's email, role, and account state.
* **Success:** `200 OK`
* **Errors:** `401 Unauthorized`

### `POST /api/auth/password-reset/request`
* **Role:** Public
* **Description:** Enqueues a secure password reset email job. Returns `200 OK` identically for known/unknown emails to prevent enumeration.
* **Request Body:** `{"email": "user@example.com"}`
* **Success:** `200 OK` (`{"message": "If the email is registered, password reset instructions have been sent."}`)

### `POST /api/auth/password-reset/confirm`
* **Role:** Public
* **Description:** Resets the password using a single-use token and revokes all active sessions for the user.
* **Request Body:**
  ```json
  {
    "token": "raw-hex-token",
    "newPassword": "NewPassword123!"
  }
  ```
* **Success:** `200 OK` (`{"message": "Password has been reset successfully."}`)

---

## 2. TPO Account Administration (Day 5 T09, Day 8 T15)

All endpoints require `ROLE_TPO` and authenticated session.

### `GET /api/admin/students`
* **Query Params:** `state` (`all`, `pending`, `active`, `deactivated`), `page` (default 0), `size` (default 20)
* **Success:** `200 OK` (`Page<StudentAccountSummary>`)

### `GET /api/admin/students/{id}/profile`
* **Query Params:** `resumePage`, `resumeSize`
* **Success:** `200 OK` (`TpoStudentDetailResponse`: includes account summary, full profile, verified academic record, and paginated resume versions).

### `POST /api/admin/students/{id}/approve`
* **Request Body:** `{"reason": "Verified enrollment credentials"}`
* **Success:** `200 OK` (`AccountStateChangeResponse`). Inserts `account_audit_logs`.

### `POST /api/admin/students/{id}/deactivate`
* **Request Body:** `{"reason": "Disciplinary suspension"}`
* **Success:** `200 OK`. Updates state to `DEACTIVATED`, inserts audit log, revokes all active sessions.

### `POST /api/admin/students/{id}/reactivate`
* **Request Body:** `{"reason": "Reinstated"}`
* **Success:** `200 OK`. Updates state to `APPROVED`, inserts audit log.

---

## 3. Student Profile & Experience (Day 6 T11, Day 8 T15)

All endpoints require `ROLE_STUDENT`.

### `GET /api/student/profile`
* **Success:** `200 OK` (`ProfileResponse`: personal info, skills, projects, internships, certifications, completeness percentage, checklist).

### `PUT /api/student/profile/draft`
* **Description:** Saves profile draft without requiring all mandatory fields.
* **Request Body:** `ProfileSaveRequest`
* **Success:** `200 OK` (`ProfileResponse`)

### `POST /api/student/profile/submit`
* **Description:** Validates all required checklist fields and transitions profile state to `SUBMITTED`.
* **Success:** `200 OK` (`ProfileResponse`)
* **Errors:** `400 Bad Request` if required fields are missing.

---

## 4. Academic Verification & Correction (Days 6–7: T12, T13)

### Student Academic Endpoints (`ROLE_STUDENT`)
* **`GET /api/student/academics`**: Returns student's `AcademicRecordResponse` or 404 if not yet created.
* **`POST /api/student/academics`**: Submits academic data (`tenthPercentage`, `twelfthPercentage`, `diplomaPercentage`, `cgpa`, `backlogCount`, `gapYears`) for TPO verification.
* **`POST /api/student/academics/corrections`**: Submits a correction request on an already verified academic record with proposed values and `correctionReason`.
* **`GET /api/student/academics/corrections/history`**: Returns paginated correction request history with TPO decisions.

### TPO Academic Verification Endpoints (`ROLE_TPO`)
* **`GET /api/admin/academic-verifications/queue`**: Paginated pending academic verification submissions.
* **`POST /api/admin/academic-verifications/{recordId}/approve?expectedSubmissionVersion={v}`**: Approves submission, creates immutable `VerifiedAcademicSnapshot`, returns `200 OK`.
* **`POST /api/admin/academic-verifications/{recordId}/reject?expectedSubmissionVersion={v}`**: Rejects submission with reason, returns `200 OK`.

### TPO Academic Correction Endpoints (`ROLE_TPO`)
* **`GET /api/admin/academic-corrections/queue`**: Paginated pending correction requests.
* **`POST /api/admin/academic-corrections/{id}/approve?expectedLockVersion={v}`**: Approves correction, activates new academic version, saves new snapshot.
* **`POST /api/admin/academic-corrections/{id}/reject?expectedLockVersion={v}`**: Rejects correction with reason, leaves verified snapshot untouched.

---

## 5. Private Resume Storage (Day 7 T14)

All endpoints require `ROLE_STUDENT`.

### `POST /api/student/resumes` (Multipart)
* **Form Param:** `file` (PDF only, max 5 MB)
* **Description:** Uploads PDF to private Supabase storage with unique key, calculates SHA-256 checksum, sets newly uploaded version as active.
* **Success:** `200 OK` (`StudentResumeResponse`)

### `GET /api/student/resumes`
* **Success:** `200 OK` (`Page<StudentResumeResponse>`)

### `PUT /api/student/resumes/{versionId}/active`
* **Description:** Sets specified version as active for placement applications.
* **Success:** `200 OK` (`StudentResumeResponse`)

### `GET /api/student/resumes/{versionId}/download`
* **Description:** Validates ownership and generates a time-limited signed download URL.
* **Success:** `200 OK` (`{"downloadUrl": "https://..."}`)

---

## 6. Companies & Drive Drafts (Day 8 T16)

All endpoints require `ROLE_TPO`.

### `POST /api/tpo/companies` & `PUT /api/tpo/companies/{id}`
* **Request Body:** `{"name": "Google", "website": "https://google.com", "sector": "Tech", "location": "Bangalore"}`
* **Validation:** Unique name, valid URL scheme.

### `GET /api/tpo/companies` & `GET /api/tpo/companies/{id}`
* **Success:** `200 OK` (Paginated or single `CompanyResponse`).

### `POST /api/tpo/drive-drafts` & `PUT /api/tpo/drive-drafts/{id}`
* **Request Body:** `DriveDraftSaveRequest` (companyId, title, role, location, packageLpa, eligibleBatch, eligibleBranches, minimumCgpa, maximumBacklogs, applicationDeadline, description, attachmentUrl).
* **Validation:** Positive package, CGPA 0–10, non-negative backlogs, future deadline, plain text description (no HTML).
* **Isolation:** Drafts remain in `DRAFT` status and cannot be seen by students.

---

## 7. Drive Lifecycle & Explainable Eligibility (Day 9: T17, T18)

### TPO Drive Lifecycle (`ROLE_TPO`)
* **`GET /api/tpo/drives`**: Lists lifecycle drives filtered by status (`PUBLISHED`, `CLOSED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`).
* **`GET /api/tpo/drives/{driveId}/history`**: Returns full `DriveLifecycleAuditResponse` history.
* **`POST /api/tpo/drives/{driveId}/publish`**: Freezes `DriveCriteriaSnapshot` (version 1), transitions from `DRAFT` to `PUBLISHED`, creates audit entry.
* **`POST /api/tpo/drives/{driveId}/close`**: Requires `reason`. Transitions to `CLOSED`.
* **`POST /api/tpo/drives/{driveId}/cancel`**: Requires `reason`. Transitions to `CANCELLED`.
* **`POST /api/tpo/drives/{driveId}/start`**: Transitions to `IN_PROGRESS`.
* **`POST /api/tpo/drives/{driveId}/complete`**: Transitions to `COMPLETED`.
* **`POST /api/tpo/drives/{driveId}/extend-deadline`**: Requires `newDeadline` (later than current) and `reason`. Bumps criteria version (e.g., version 2), freezes new snapshot, creates audit log.

### Student Drive Eligibility (`ROLE_STUDENT`)
* **`GET /api/student/drives/{driveId}/eligibility`**:
  * Evaluates student against frozen `DriveCriteriaSnapshot`.
  * Success `200 OK`:
    ```json
    {
      "driveId": 1,
      "eligible": false,
      "reasonCodes": [
        "PROFILE_INCOMPLETE",
        "ACADEMICS_UNVERIFIED",
        "CGPA_LOW",
        "BACKLOG_LIMIT",
        "BRANCH_NOT_ALLOWED",
        "BATCH_NOT_ALLOWED",
        "DEADLINE_PASSED",
        "DRIVE_NOT_OPEN"
      ],
      "criteriaVersion": 1,
      "academicVersion": 2
    }
    ```

---

## 8. Student Drive Discovery & Applications (Day 10: T19, T20)

All endpoints require `ROLE_STUDENT`.

### `GET /api/student/drives`
* **Role:** `ROLE_STUDENT`
* **Description:** Lists placement drives visible to students with criteria snapshots, company details, and deadline countdowns.
* **Query Parameters:**
  * `search` (optional string): Case-insensitive match on company name, title, or role.
  * `branch` (optional string): e.g. `CSE`, `IT`, `ECE`.
  * `batch` (optional string): e.g. `2027`, `2028`.
  * `status` (optional string): `PUBLISHED`, `IN_PROGRESS`, `CLOSED`, `COMPLETED`, `CANCELLED` (whitelisted; defaults to all non-DRAFT visible drives).
  * `page` (optional integer, default `0`, min `0`).
  * `size` (optional integer, default `10`, min `1`, max `50`).
* **Success `200 OK`:**
  ```json
  {
    "content": [
      {
        "driveId": 100,
        "companyName": "Acme Technologies",
        "title": "Graduate Trainee",
        "role": "Backend Developer",
        "location": "Bangalore",
        "packageLpa": 12.5,
        "status": "PUBLISHED",
        "eligibleBatch": "2027",
        "eligibleBranches": "CSE\nIT",
        "minimumCgpa": 7.50,
        "maximumBacklogs": 0,
        "applicationDeadline": "2026-10-24T18:00:00",
        "criteriaVersion": 1
      }
    ],
    "totalElements": 1,
    "totalPages": 1,
    "number": 0,
    "size": 10
  }
  ```

### `POST /api/student/drives/{driveId}/applications`
* **Role:** `ROLE_STUDENT`
* **Description:** Atomically submits a placement application for the authenticated student against an open drive before deadline.
* **Security Check:** Student identity is resolved via Spring Security authenticated principal session (`authentication.getName()`). Students cannot apply on behalf of other users.
* **Transactional Invariants:**
  1. Re-validates drive status and application deadline at submit time.
  2. Re-validates student eligibility (academics, profile, criteria).
  3. Checks existing application via `DriveApplicationRepository.existsByDrive_IdAndStudent_Id` and enforces database uniqueness constraint `uq_drive_application_student`.
  4. Snapshots the student's current active resume version ID (`resume_version_id`) via `StudentResumeService.requireActiveResumeVersionIdForApplication()`.
  5. Snapshots criteria version and academic verification version.
* **Success `200 OK`:**
  ```json
  {
    "applicationId": 1001,
    "driveId": 100,
    "status": "SUBMITTED",
    "appliedAt": "2026-10-17T18:23:00",
    "criteriaVersion": 1,
    "academicVersion": 1,
    "resumeVersionId": 77
  }
  ```
* **Errors:**
  * `400 Bad Request`: Invalid or missing drive ID.
  * `409 Conflict / 500 IllegalStateException`: Ineligible student, passed deadline, missing active resume selection, or duplicate application.

---

## 9. Application Tracking, Withdrawal, and Applicant Review (Day 11: T21, T22)

### `GET /api/student/applications`
* **Role:** `ROLE_STUDENT`
* **Description:** Lists all applications submitted by the authenticated student, ordered chronologically descending (`appliedAt DESC`).
* **Success `200 OK`:** Array of `StudentApplicationResponse` records.

### `GET /api/student/applications/{applicationId}/timeline`
* **Role:** `ROLE_STUDENT`
* **Description:** Returns the chronological status transition history and audit log for the student's own application.

### `POST /api/student/applications/{applicationId}/withdraw`
* **Role:** `ROLE_STUDENT`
* **Description:** Irreversibly withdraws an application.
* **Preconditions:** Drive status must be `PUBLISHED` or `IN_PROGRESS`; application deadline must not have passed; application status must be `SUBMITTED`.
* **Payload:** `WithdrawApplicationRequest` (`reason`: mandatory string up to 500 chars).
* **Success `200 OK`:** `ApplicationWithdrawalResponse`.

### `GET /api/tpo/drives/{driveId}/applicants`
* **Role:** `ROLE_TPO`
* **Description:** Returns paginated, enriched applicant review records with deterministic sorting (`ORDER BY appliedAt DESC, id DESC`).
* **Query Parameters:**
  * `branch` (optional string): Filter by student branch.
  * `status` (optional string): Filter by application status (`SUBMITTED`, `UNDER_REVIEW`, `IN_PROCESS`, `SHORTLISTED`, `SELECTED`, `REJECTED`, `WITHDRAWN`).
  * `search` (optional string): Case-insensitive match on student name, roll number, or email.
  * `eligibilityReason` (optional string): 7-option compliance filter: `ELIGIBLE`, `PROFILE_INCOMPLETE`, `ACADEMICS_UNVERIFIED`, `CGPA_LOW`, `BACKLOG_LIMIT`, `BRANCH_NOT_ALLOWED`, `BATCH_NOT_ALLOWED`.
  * `page` (optional int, default `0`).
  * `size` (optional int, default `20`, max `100`).
* **Success `200 OK`:** Page of `ApplicantReviewResponse`.

### `GET /api/tpo/drives/{driveId}/applicants/export`
* **Role:** `ROLE_TPO`
* **Description:** Streams a spreadsheet-safe CSV export of applicants filtered by branch, status, search, and eligibilityReason.
* **CSV Format:** Includes `Student ID` at column index 4. Formula injection characters (`=`, `+`, `-`, `@`, `\t`, `\r`) are neutralized with a leading single quote. Sensitive credentials excluded.

### `GET /api/tpo/applications/{applicationId}/timeline`
* **Role:** `ROLE_TPO`
* **Description:** Returns full audit timeline and reason logs for any drive application.

---

## 14. Background Jobs & Notification APIs (Day 12: T23, T24)

### `GET /api/tpo/jobs/failed`
* **Role:** `ROLE_TPO`
* **Description:** Returns paginated list of failed durable background jobs for diagnosis. Sensitive payload details and secrets are omitted from the response.
* **Query Parameters:**
  * `page` (optional int, default `0`).
  * `size` (optional int, default `20`, max `100`).
* **Success `200 OK`:** Page of `FailedJobResponse` (`id`, `jobType`, `status`, `attempts`, `runAfter`, `lastError`, `createdAt`, `updatedAt`).

### `GET /api/notifications`
* **Role:** `ROLE_STUDENT`
* **Description:** Returns paginated notifications for the authenticated student (`ORDER BY createdAt DESC, id DESC`). Automatically transitions `ACCEPTED` notifications to `DELIVERED`.
* **Query Parameters:**
  * `page` (optional int, default `0`).
  * `size` (optional int, default `20`, max `50`).
* **Success `200 OK`:** Page of `NotificationResponse` (`id`, `title`, `message`, `notificationType`, `status`, `readAt`, `acknowledgedAt`, `createdAt`).

### `GET /api/notifications/unread-count`
* **Role:** `ROLE_STUDENT`
* **Description:** Returns count of notifications not yet marked `READ` or `ACKNOWLEDGED`.
* **Success `200 OK`:** JSON object `{ "unreadCount": <number> }`.

### `POST /api/notifications/{id}/read`
* **Role:** `ROLE_STUDENT`
* **Description:** Marks a notification as `READ`. Strictly scoped to notifications owned by the authenticated student; unauthorized updates return `404 NOT FOUND` or `403 FORBIDDEN`.
* **Success `200 OK`:** `204 NO CONTENT`.

### `POST /api/notifications/{id}/acknowledge`
* **Role:** `ROLE_STUDENT`
* **Description:** Explicitly marks a notification as `ACKNOWLEDGED`. Distinct from `read`. Strictly scoped to the authenticated student.
* **Success `200 OK`:** `204 NO CONTENT`.

### `POST /api/tpo/announcements`
* **Role:** `ROLE_TPO`
* **Description:** Creates an administrative announcement broadcast targeted to a specific audience (`ALL`, `BRANCH`, `BATCH`, `DRIVE`). Generates in-app notifications for matching students and optionally enqueues companion email background jobs. Withdrawn drive applicants are excluded from `DRIVE` targeting.
* **Payload:** `CreateAnnouncementRequest` (`title`, `message`, `targetAudience`, `targetBranch`, `targetBatch`, `targetDriveId`, `sendCompanionEmail`).
* **Success `201 CREATED`:** `AnnouncementResponse` (`id`, `title`, `message`, `targetAudience`, `targetBranch`, `targetBatch`, `targetDriveId`, `createdByName`, `createdAt`).

### `GET /api/tpo/announcements`
* **Role:** `ROLE_TPO`
* **Description:** Returns paginated historical list of announcements broadcast by TPOs (`ORDER BY createdAt DESC`).
* **Query Parameters:**
  * `page` (optional int, default `0`).
  * `size` (optional int, default `20`, max `50`).
* **Success `200 OK`:** Page of `AnnouncementResponse`.

---

## 15. Ordered Drive Rounds & Prerequisites (Day 13: T25, T26)

All endpoints require `ROLE_TPO` and authenticated session.

### `GET /api/tpo/drives/{driveId}/rounds`
* **Role:** `ROLE_TPO`
* **Description:** Returns ordered list of rounds configured for a drive, sorted deterministically by `roundSequence ASC`.
* **Success `200 OK`:** List of `DriveRoundResponse` (`id`, `driveId`, `roundSequence`, `name`, `roundType`, `description`, `prerequisiteRule`, `status`, `resultsPublished`, `publishedAt`, `totalParticipants`, `qualifiedCount`, `createdAt`).

### `POST /api/tpo/drives/{driveId}/rounds`
* **Role:** `ROLE_TPO`
* **Description:** Creates a new round in the drive sequence. Rejects duplicate sequence numbers with `400 Bad Request`. Automatically configures prerequisite rules (`PREREQUISITE_NONE` for Round 1, `QUALIFIED_PREVIOUS_ROUND` for subsequent rounds). Records an audit log entry.
* **Payload:** `CreateRoundRequest` (`roundSequence` min 1, `name` max 100 chars, `roundType` enum/string, `description`).
* **Success `201 CREATED`:** `DriveRoundResponse`.

### `PUT /api/tpo/drives/{driveId}/rounds/{roundId}`
* **Role:** `ROLE_TPO`
* **Description:** Updates round name, round type, and description. Sequence modifications are prohibited. If round results have already been published, modifications are rejected with `409 Conflict`.
* **Payload:** `UpdateRoundRequest` (`name`, `roundType`, `description`).
* **Success `200 OK`:** `DriveRoundResponse`.

### `DELETE /api/tpo/drives/{driveId}/rounds/{roundId}`
* **Role:** `ROLE_TPO`
* **Description:** Deletes a round. Fails with `409 Conflict` if results have already been recorded or published, or if subsequent rounds exist in sequence.
* **Success `204 NO CONTENT`:** Empty body.

### `GET /api/tpo/drives/{driveId}/rounds/{roundId}/participants`
* **Role:** `ROLE_TPO`
* **Description:** Returns dynamic participant read model for the round.
  * For Round 1: derived from all submitted, non-withdrawn drive applications.
  * For Round N (N > 1): derived **strictly** from candidates who were marked `QUALIFIED` in Round N - 1.
* **Success `200 OK`:** List of `RoundParticipantResponse` (`studentId`, `fullName`, `email`, `rollNumber`, `branch`, `batch`, `cgpa`, `applicationId`, `qualificationStatus`, `score`, `remarks`).

### `POST /api/tpo/drives/{driveId}/rounds/{roundId}/results`
* **Role:** `ROLE_TPO`
* **Description:** Records or updates draft qualification statuses, scores, and feedback for participants. Validates that every evaluated student is an eligible participant of this round. Blocked if round results are already published.
* **Payload:** List of `RecordRoundResultRequest` (`studentId`, `status` [PENDING, QUALIFIED, REJECTED, ON_HOLD, ATTENDED, ABSENT], `score`, `remarks`).
* **Success `200 OK`:** `200 OK` (`{"message": "Results recorded successfully"}`).

### `POST /api/tpo/drives/{driveId}/rounds/{roundId}/publish`
* **Role:** `ROLE_TPO`
* **Description:** Atomically publishes round results, locking them against further edits.
  * Prevents out-of-order publication: Round N can only be published if Round N - 1 results are already published.
  * Protected by optimistic locking (`@Version` on `drive_rounds`) to prevent concurrent publication races (returns `409 Conflict` on race).
  * Automatically enqueues candidate email notifications via `JobQueueService.enqueueAfterCommit("EMAIL", ...)` strictly after transaction commit.
  * Unlocks participant qualification eligibility for Round N + 1.
* **Success `200 OK`:** `DriveRoundResponse` with `resultsPublished: true` and `publishedAt`.

---

## 16. Manual Result Review & Atomic Publication (Day 14: T27, T28)

All endpoints require `ROLE_TPO` and authenticated session.

### `GET /api/tpo/drives/{driveId}/rounds/{roundId}/preview`
* **Role:** `ROLE_TPO`
* **Description:** Returns aggregate candidate evaluation distribution and validation warnings before atomic publication.
* **Success `200 OK`:** `RoundPreviewResponse`
  ```json
  {
    "driveId": 100,
    "roundId": 1,
    "roundSequence": 1,
    "roundName": "Online Coding Assessment",
    "totalParticipants": 45,
    "evaluatedCount": 42,
    "unevaluatedCount": 3,
    "shortlistedCount": 28,
    "rejectedCount": 10,
    "onHoldCount": 4,
    "attendedCount": 0,
    "absentCount": 0,
    "warnings": [
      "Warning: 3 participant(s) still have unevaluated or PENDING status."
    ]
  }
  ```

---

## 17. Student Result Timeline & CSV Result Staging (Day 15: T29, T30)

### `GET /api/student/applications/{applicationId}/timeline`
* **Role:** `ROLE_STUDENT`
* **Description:** Returns the complete student application journey including drive/company details, audit events, and student-authorized published round outcomes.
* **Security & Isolation Invariants:**
  1. Student can only access their own application details (`student.getId().equals(application.getStudent().getId())`). Non-owner access returns `400 Bad Request` (`{"message": "Application not found"}`).
  2. Draft/unpublished round outcomes are masked: if `results_published == false`, student status is masked to `"PENDING"`, score to `null`, and displayCopy to `"Result pending"`.
  3. Private TPO remarks (`remarks` on `drive_round_results`) are strictly excluded from the DTO.
  4. Rejected students cannot see later-round schedules: once a candidate is `REJECTED` or `ABSENT` in Round $K$, subsequent rounds ($K+1\dots$) are truncated and concealed from the payload.
* **Success `200 OK`:** `DriveApplicationTimelineResponse`
  ```json
  {
    "applicationId": 1001,
    "driveId": 100,
    "companyName": "Acme Technologies",
    "driveTitle": "Software Development Engineer",
    "role": "Backend Developer",
    "location": "Bangalore",
    "currentStatus": "SHORTLISTED",
    "appliedAt": "2026-10-17T18:23:00",
    "withdrawnAt": null,
    "withdrawalReason": null,
    "criteriaVersion": 1,
    "academicVersion": 1,
    "resumeVersionId": 77,
    "rounds": [
      {
        "roundId": 1,
        "roundSequence": 1,
        "roundName": "Online Coding Assessment",
        "roundType": "ONLINE_TEST",
        "description": "DSA and problem solving",
        "roundStatus": "COMPLETED",
        "resultsPublished": true,
        "publishedAt": "2026-10-18T12:00:00",
        "studentResultStatus": "QUALIFIED",
        "studentScore": "92/100",
        "displayCopy": "Qualified for next round",
        "nextStepAdvice": "You have advanced to Round 2 (Technical Interview). Prepare for the upcoming schedule."
      }
    ],
    "events": [
      {
        "auditId": 10,
        "eventType": "APPLIED",
        "fromStatus": null,
        "toStatus": "SUBMITTED",
        "actorRole": "STUDENT",
        "actorEmail": "student@college.edu",
        "reason": "Application submitted",
        "timestamp": "2026-10-17T18:23:00"
      }
    ]
  }
  ```

### `POST /api/tpo/drives/{driveId}/rounds/{roundId}/results/csv/upload`
* **Role:** `ROLE_TPO`
* **Description:** Parses and validates an uploaded candidate evaluation CSV in a staging sandbox.
* **Transactional Invariant:** Uploading a CSV **does not directly mutate** live results (`drive_round_results` and `drive_applications` remain 100% untouched). Staging records are written only to `csv_result_staging_batches` and `csv_result_staging_rows`.
* **Required CSV Columns:** `application_id,student_roll,status,note`
* **Validation Engine:** Detects unknown application IDs, duplicate rows within batch, invalid status strings (allowed: `QUALIFIED`, `REJECTED`, `ON_HOLD`, `ATTENDED`, `ABSENT`), student roll mismatches against academic profiles, and candidates ineligible for Round N.
* **Formula Injection Safety:** Neutralizes formula execution triggers (`=`, `+`, `-`, `@`, `\t`, `\r`) via `CsvFormulaSanitizer`.
* **Payload:** `multipart/form-data` with parameter `file`.
* **Success `201 CREATED`:** `CsvStagingBatchResponse`
  ```json
  {
    "batchId": 50,
    "roundId": 1,
    "roundSequence": 1,
    "roundName": "Online Coding Assessment",
    "originalFilename": "results.csv",
    "totalRows": 25,
    "validRows": 24,
    "invalidRows": 1,
    "status": "STAGED",
    "createdAt": "2026-10-19T23:30:00",
    "rows": [
      {
        "rowId": 101,
        "rowIndex": 1,
        "applicationId": 1001,
        "studentRoll": "21CS001",
        "status": "QUALIFIED",
        "note": "Strong performance",
        "valid": true,
        "errorMessage": null
      },
      {
        "rowId": 102,
        "rowIndex": 2,
        "applicationId": 9999,
        "studentRoll": "21CS099",
        "status": "QUALIFIED",
        "note": null,
        "valid": false,
        "errorMessage": "Unknown application_id: 9999"
      }
    ]
  }
  ```

### `GET /api/tpo/drives/{driveId}/rounds/{roundId}/results/csv/template`
* **Role:** `ROLE_TPO`
* **Description:** Generates and downloads a standardized CSV template containing the exact required columns (`application_id,student_roll,status,note`) matching parser expectations.
* **Headers:** `Content-Type: text/csv; charset=UTF-8`, `Content-Disposition: attachment; filename="round-{roundId}-results-template.csv"`.

### `GET /api/tpo/drives/{driveId}/rounds/{roundId}/results/csv/batches/{batchId}`
* **Role:** `ROLE_TPO`
* **Description:** Retrieves staging batch summary and row-level validation reports.
* **Success `200 OK`:** `CsvStagingBatchResponse`.

### `GET /api/tpo/drives/{driveId}/rounds/{roundId}/results/csv/batches`
* **Role:** `ROLE_TPO`
* **Description:** Lists all staging batches uploaded for the target round ordered by `createdAt DESC`.
* **Success `200 OK`:** Array of `CsvStagingBatchResponse`.

---

## 18. Scheduling Resource Management & Conflict-Safe Allocations (Day 18: T35, T36)

All TPO scheduling endpoints require `ROLE_TPO` and authenticated session.

### `GET /api/tpo/scheduling/rooms`
* **Query Params:** `activeOnly` (optional boolean, default `false`)
* **Description:** Retrieves all configured interview rooms and venues.
* **Success `200 OK`:** Array of `RoomResponse` (`id`, `name`, `building`, `locationDetail`, `capacity`, `isActive`, `notes`).

### `POST /api/tpo/scheduling/rooms`
* **Payload:** `CreateRoomRequest` (`name`, `building`, `locationDetail`, `capacity`, `notes`).
* **Success `201 CREATED`:** `RoomResponse`.

### `GET /api/tpo/scheduling/panels`
* **Query Params:** `driveId` (optional), `roundId` (optional), `activeOnly` (optional)
* **Description:** Retrieves configured interview panels with associated members.
* **Success `200 OK`:** Array of `PanelResponse`.

### `POST /api/tpo/scheduling/allocations/check-conflict`
* **Payload:** `ConflictCheckRequest` (`roomId`, `studentId`, `panelMemberId`, `startTime`, `endTime`, `excludeAllocationId`).
* **Success `200 OK`:** `ConflictCheckResponse` (`hasConflict` boolean, `message`, `details` array).

### `POST /api/tpo/scheduling/allocations`
* **Payload:** `CreateAllocationRequest` (`driveId`, `roundId`, `studentId`, `panelId`, `panelMemberId`, `roomId`, `startTime`, `endTime`, `notes`).
* **Description:** Safely books an interview allocation using pessimistic locking (`PESSIMISTIC_WRITE`) preventing concurrent double bookings across rooms, students, and interviewers. Rejects collisions with `409 Conflict`.
* **Success `201 CREATED`:** `AllocationResponse`.

### `POST /api/tpo/scheduling/allocations/{id}/cancel`
* **Payload:** `CancelAllocationRequest` (`reason`).
* **Description:** Cancels allocation and frees all reserved resources.
* **Success `200 OK`:** `AllocationResponse` with `status: "CANCELLED"`.

---

## 19. Manual Schedule Allocation & Deterministic Schedule Proposal (Day 19: T37, T38)

### `GET /api/tpo/scheduling/rounds/{roundId}/queue`
* **Role:** `ROLE_TPO`
* **Description:** Delivers qualified candidate scheduling queue for the round.
  * For Round 1: derived from drive applications.
  * For Round N (N > 1): derived from qualified candidates in Round N - 1.
* **Success `200 OK`:** Array of `ScheduleQueueParticipantResponse` (`studentId`, `fullName`, `rollNumber`, `branch`, `email`, `isAllocated`, `allocationId`, `allocationStatus`, `proposalStatus`, `startTime`, `endTime`, `roomId`, `roomName`, `panelId`, `panelName`, `panelMemberId`, `panelMemberName`, `generatedBy`).

### `POST /api/tpo/scheduling/rounds/{roundId}/proposals/generate`
* **Role:** `ROLE_TPO`
* **Payload:** `GenerateProposalRequest` (`driveId`, `roundId`, `slotDurationMinutes`, `breakDurationMinutes`, `windowStart`, `windowEnd`, `panelIds`, `roomIds`).
* **Description:** Deterministic matching algorithm: sorts candidates (`rollNumber ASC, id ASC`), assigns earliest available non-conflicting slot from panel availability and rooms.
* **Success `200 OK`:** `ScheduleProposalResponse` (`totalCandidatesCount`, `proposedCount`, `unallocatedCount`, `proposedAllocations`, `unallocatedStudents` with diagnostic reasons).

### `GET /api/tpo/scheduling/rounds/{roundId}/proposals`
* **Role:** `ROLE_TPO`
* **Description:** Retrieves draft proposed interview allocations for review.
* **Success `200 OK`:** Array of `AllocationResponse` with `proposalStatus: "PROPOSED"`.

### `POST /api/tpo/scheduling/proposals/{id}/accept`
* **Role:** `ROLE_TPO`
* **Description:** Accepts a proposed allocation, transitioning `proposalStatus` to `ACCEPTED` and locking it in draft schedule.
* **Success `200 OK`:** `AllocationResponse`.

### `POST /api/tpo/scheduling/proposals/{id}/reject`
* **Role:** `ROLE_TPO`
* **Payload:** `RejectProposalRequest` (`reason`).
* **Description:** Rejects a proposal, transitioning `proposalStatus` to `REJECTED` and `status` to `CANCELLED`.
* **Success `200 OK`:** `AllocationResponse`.

### `POST /api/tpo/scheduling/rounds/{roundId}/proposals/accept-all`
* **Role:** `ROLE_TPO`
* **Description:** Accepts all pending proposed allocations for the round.
* **Success `200 OK`:** `{"message": "Accepted all proposed allocations", "acceptedCount": N}`.

### `DELETE /api/tpo/scheduling/rounds/{roundId}/proposals`
* **Role:** `ROLE_TPO`
* **Description:** Deletes all pending proposed allocations for the round.
* **Success `200 OK`:** `{"message": "Cleared proposals", "clearedCount": N}`.

### `GET /api/student/schedules`
* **Role:** `ROLE_STUDENT`
* **Description:** Returns interview schedules for the logged-in student.
* **Privacy & Isolation Invariant:** Strictly filters `is_published = true`. Unpublished draft schedules (Day 19 drafts) are concealed and return empty.
* **Success `200 OK`:** Array of `StudentScheduleResponse`.

---

## 20. Schedule Publication & Candidate Acknowledgement (Day 20: T39)

### `POST /api/tpo/scheduling/rounds/{roundId}/publish`
* **Role:** `ROLE_TPO`
* **Payload:** `PublishScheduleRequest` (`notes`).
* **Description:** Atomically verifies and publishes all draft/active interview allocations for the specified drive round.
  * Re-runs transactional conflict verification across rooms, panel members, and students under pessimistic locking.
  * If any collision or room/panel/student double-booking is detected, aborts with `409 Conflict` (`PUBLISH_CONFLICT`) and triggers full transaction rollback.
  * On success, updates all round allocations to `is_published = true`, sets `published_at = NOW()`, records an entry in `published_schedule_versions`, and records publication history.
  * Asynchronously enqueues reminder notifications via `JobQueueService.enqueueAfterCommit`.
* **Success `200 OK`:** `PublishScheduleResponse` (`roundId`, `scheduleVersion`, `publishedCount`, `publishedAt`, `notes`).
* **Errors:** `400 Bad Request` (no allocations or invalid state), `409 Conflict` (collision detected).

### `GET /api/tpo/scheduling/rounds/{roundId}/versions`
* **Role:** `ROLE_TPO`
* **Description:** Lists all published schedule versions and audit metadata for a drive round.
* **Success `200 OK`:** Array of `PublishedScheduleVersionResponse` (`id`, `roundId`, `scheduleVersion`, `publishedAt`, `publishedByEmail`, `allocationCount`, `notes`).

### `POST /api/student/schedules/{allocationId}/acknowledge`
* **Role:** `ROLE_STUDENT`
* **Description:** Allows the authenticated student to acknowledge receipt and confirmation of their published interview slot for the current `schedule_version`.
  * Verifies ownership: the allocation must belong to the requesting student.
  * Enforces publication check: unpublished allocations cannot be acknowledged.
  * Idempotent: duplicate calls return existing acknowledgement without creating duplicate records.
  * Backed by `schedule_acknowledgements` table with unique constraint `(student_id, allocation_id, schedule_version)`.
* **Success `200 OK`:** `ScheduleAcknowledgementResponse` (`id`, `allocationId`, `studentId`, `scheduleVersion`, `acknowledgedAt`, `isAcknowledged`).
* **Errors:** `400 Bad Request` (unpublished allocation), `403 Forbidden` (not student's allocation), `404 Not Found`.

---

## 21. Rescheduling & Allocation Audit History (Day 20: T40)

### `POST /api/tpo/scheduling/allocations/{id}/reschedule`
* **Role:** `ROLE_TPO`
* **Payload:** `RescheduleAllocationRequest` (`newStartTime`, `newEndTime`, `newRoomId`, `newPanelMemberId`, `reason`, `notes`).
* **Description:** Reschedules an existing interview allocation to a new time window, room, or panel member.
  * Mandatory reason: rejects empty or blank reasons with `400 Bad Request`.
  * Concurrency safety: acquires pessimistic write locks on room, panel, panel member, student, and allocation.
  * Conflict checks: verifies new interval against interviewer availability slots and overlapping room, student, and interviewer allocations (excluding self ID).
  * Versioning & State Transition: increments `schedule_version`, sets `rescheduled_at = NOW()`, and resets `status = 'SCHEDULED'`.
  * Acknowledgement Invalidation: candidate acknowledgement is invalidated for the new schedule version.
  * Reminder Suppression: stale schedule version reminder jobs are suppressed by `ReminderJobHandler` via version mismatch checks.
  * Audit Log: inserts an immutable record into `interview_allocation_history` with action `RESCHEDULED`.
* **Success `200 OK`:** `AllocationResponse` (includes `scheduleVersion`, `rescheduledAt`, `roomName`, `startTime`, `endTime`).
* **Errors:** `400 Bad Request` (missing reason, invalid time), `409 Conflict` (slot collision).

### `POST /api/tpo/scheduling/allocations/{id}/cancel`
* **Role:** `ROLE_TPO`
* **Payload:** `CancelAllocationRequest` (`reason`).
* **Description:** Cancels an interview allocation with mandatory reason tracking.
  * Sets `status = 'CANCELLED'` and records `cancellation_reason`.
  * Releases room, interviewer availability, and student time slot.
  * Inserts an immutable record into `interview_allocation_history` with action `CANCELLED`.
* **Success `200 OK`:** `AllocationResponse` with `status: "CANCELLED"`.
* **Errors:** `400 Bad Request` (missing reason or already cancelled), `404 Not Found`.

### `GET /api/tpo/scheduling/allocations/{id}/history`
* **Role:** `ROLE_TPO`
* **Description:** Retrieves the chronological audit history of all actions performed on an allocation (PUBLISHED, RESCHEDULED, CANCELLED).
* **Success `200 OK`:** Array of `AllocationHistoryResponse` (`id`, `allocationId`, `actionType`, `scheduleVersion`, `previousStartTime`, `previousEndTime`, `previousRoomId`, `previousRoomName`, `previousPanelMemberId`, `previousPanelMemberName`, `newStartTime`, `newEndTime`, `newRoomId`, `newRoomName`, `newPanelMemberId`, `newPanelMemberName`, `reason`, `actorEmail`, `createdAt`).

### `GET /api/student/schedules/{allocationId}/history`
* **Role:** `ROLE_STUDENT`
* **Description:** Student retrieves the chronological audit history for their own allocated interview slot.
  * Verifies ownership: student can only view history for their own allocation.
* **Success `200 OK`:** Array of `AllocationHistoryResponse`.
* **Errors:** `403 Forbidden` (not student's allocation), `404 Not Found`.

---

## 22. Student Schedule Views & RFC 5545 Calendar Feed (Day 21: T41)

### `GET /api/student/schedules/{allocationId}/calendar.ics`
* **Role:** `ROLE_STUDENT`
* **Description:** Generates and downloads an RFC 5545 compliant iCalendar (`.ics`) file for a single published interview slot.
  * Verifies student ownership: returns `403 Forbidden` if the allocation belongs to another student.
  * Enforces publication check: unpublished draft allocations return `400 Bad Request`.
  * Timezone & UTC handling: Converts campus wall-clock `LocalDateTime` to UTC `Instant` formatted as `yyyyMMddTHHmmssZ`.
  * Content disposition: `attachment; filename="interview-allocation-{id}.ics"`. Content-Type: `text/calendar;charset=UTF-8`.
  * Status handling: Active interviews emit `STATUS:CONFIRMED`; cancelled schedules emit `STATUS:CANCELLED` with RFC 5545 SEQUENCE update.
  * Includes `UID:interview-allocation-{id}@placementdesk`, `SUMMARY`, `DESCRIPTION`, `LOCATION` (Room + Building), `ORGANIZER`, and RFC 5545 text escaping (`\,`, `\;`, `\\`, `\n`).
* **Success `200 OK`:** RFC 5545 `.ics` file stream.
* **Errors:** `400 Bad Request` (unpublished), `403 Forbidden` (cross-student access), `404 Not Found`.

### `GET /api/student/schedules/calendar.ics`
* **Role:** `ROLE_STUDENT`
* **Description:** Generates and downloads a multi-event RFC 5545 compliant `.ics` calendar feed containing all published interview slots for the authenticated student.
  * Includes active (`STATUS:CONFIRMED`) and cancelled (`STATUS:CANCELLED`) allocations for calendar clients to reconcile.
  * Strictly excludes unpublished drafts.
  * Content disposition: `attachment; filename="placementdesk-interviews.ics"`. Content-Type: `text/calendar;charset=UTF-8`.
* **Success `200 OK`:** Multi-event `.ics` file stream.

---

## 23. Placement-Day Operations Board & Interview Sessions (Day 21: T42)

### `GET /api/tpo/placement-day/rounds/{roundId}/board`
* **Role:** `ROLE_TPO`
* **Query Params:**
  * `panelId` (optional `Long`): Filter sessions assigned to a specific panel.
  * `roomId` (optional `Long`): Filter sessions assigned to a specific room.
  * `search` (optional `String`): Filter candidates by student name or roll number.
* **Description:** Loads the live operations board for a round.
  * Automatically synchronizes and initializes `InterviewSession` records for all published allocations in the round.
  * Initial state is `SCHEDULED`.
  * Returns board metadata, round details, aggregate counts per status, and session cards.
* **Success `200 OK`:** `PlacementBoardResponse` (`roundId`, `driveId`, `driveTitle`, `roundName`, `roundSequence`, `totalCount`, `scheduledCount`, `checkedInCount`, `waitingCount`, `inProgressCount`, `completedCount`, `absentCount`, `sessions`).
* **Errors:** `403 Forbidden` (non-TPO access), `404 Not Found` (round not found).

### `POST /api/tpo/placement-day/sessions/{id}/transition`
* **Role:** `ROLE_TPO`
* **Payload:** `UpdateSessionStateRequest` (`targetState`, `notes`).
* **Description:** Validates and executes a state transition on an interview session under pessimistic write locking (`findByIdForUpdate`).
  * Allowed transitions:
    * `SCHEDULED` -> `CHECKED_IN`, `ABSENT`
    * `CHECKED_IN` -> `WAITING`, `ABSENT`
    * `WAITING` -> `IN_PROGRESS`, `ABSENT`
    * `IN_PROGRESS` -> `COMPLETED`, `ABSENT`
    * `ABSENT` -> `CHECKED_IN` (late arrival re-admission)
    * `COMPLETED` -> terminal state (no transitions allowed)
  * Records transition timestamp (`checked_in_at`, `waiting_at`, `started_at`, `completed_at`, `absent_at`).
  * Appends notes with timestamps to operational audit notes.
  * **Architectural Invariant:** Zero mutation on `drive_round_results` table. Operational attendance remains strictly decoupled from academic round outcomes.
* **Success `200 OK`:** `InterviewSessionResponse`.
* **Errors:** `400 Bad Request` (invalid state transition), `404 Not Found`.

### Shortcut Lifecycle Transition Endpoints
* **`POST /api/tpo/placement-day/sessions/{id}/check-in`**: Shortcut to transition session to `CHECKED_IN`.
* **`POST /api/tpo/placement-day/sessions/{id}/wait`**: Shortcut to transition session to `WAITING`.
* **`POST /api/tpo/placement-day/sessions/{id}/start`**: Shortcut to transition session to `IN_PROGRESS`.
* **`POST /api/tpo/placement-day/sessions/{id}/complete`**: Shortcut to transition session to `COMPLETED`.
* **`POST /api/tpo/placement-day/sessions/{id}/mark-absent`**: Shortcut to transition session to `ABSENT`.
* **`POST /api/tpo/placement-day/sessions/{id}/re-check-in`**: Shortcut to transition absent candidate back to `CHECKED_IN`.

---

## 24. Live Updates & Server-Sent Events (SSE) (Day 22: T43)

### `GET /api/tpo/placement-day/rounds/{roundId}/events`
* **Role:** `ROLE_TPO`
* **Produces:** `text/event-stream`
* **Description:** Establishes an authenticated Server-Sent Events (SSE) connection streaming real-time operational updates for the Placement-Day Operations Board.
  * Emits minimal refetch triggers (identifiers, state, version) whenever candidate interview sessions change state (`SESSION_UPDATED`).
  * Emits periodic heartbeat comments (`event: ping`) every 15 seconds to keep long-lived connections open through NAT gateways and proxies.
  * Connections automatically clean up on client disconnect, timeout, or completion.
  * **Security Perimeter:** Non-TPO users (including students) are strictly denied with `403 Forbidden`.
* **Success `200 OK`:** SSE stream of `LiveScheduleEvent` payloads.
* **Errors:** `401 Unauthorized`, `403 Forbidden`.

### `GET /api/student/schedules/events`
* **Role:** `ROLE_STUDENT`
* **Produces:** `text/event-stream`
* **Description:** Establishes an authenticated Server-Sent Events (SSE) connection streaming schedule publication and revision notices specifically scoped to the authenticated student.
  * Emits minimal refetch events on `SCHEDULE_PUBLISHED`, `SCHEDULE_RESCHEDULED`, `SCHEDULE_CANCELLED`, `SCHEDULE_ACKNOWLEDGED`.
  * Emits periodic heartbeat comments (`event: ping`) every 15 seconds.
  * Strictly scoped to the authenticated student's own allocations; students cannot view or intercept events for other candidates.
* **Success `200 OK`:** SSE stream of `LiveScheduleEvent` payloads.
* **Errors:** `401 Unauthorized`, `403 Forbidden`.

---

## 25. Scheduling Reliability & Failed-Work Review (Day 22: T44)

### `POST /api/tpo/scheduling/reconciliation/run`
* **Role:** `ROLE_TPO`
* **Query Params:**
  * `staleThresholdMinutes` (optional `int`, default `90`): Threshold in minutes beyond which an `IN_PROGRESS` session without completion is flagged as stale.
* **Headers:**
  * `X-Correlation-ID` (optional `String`): Distributed correlation identifier. If provided, echoed back in the response headers and stored with detected issues for end-to-end tracing.
* **Description:** Executes an on-demand reconciliation scan across interview sessions and scheduling allocations to detect operational anomalies:
  * `STALE_IN_PROGRESS_SESSION`: Sessions remaining `IN_PROGRESS` exceeding threshold minutes.
  * `ORPHAN_SESSION`: Active sessions referencing missing or `CANCELLED` scheduling allocations.
  * `INVALID_PARTICIPANT_SCHEDULE`: Active allocations assigned to unverified or disqualified students.
* **Success `200 OK`:** `ReconciliationSummaryResponse` (`openCount`, `resolvedCount`, `newlyDetectedCount`, `lastRunAt`).
* **Errors:** `401 Unauthorized`, `403 Forbidden`.

### `GET /api/tpo/scheduling/reconciliation/issues`
* **Role:** `ROLE_TPO`
* **Query Params:**
  * `status` (optional `String`, default `ALL`): Filter by `OPEN`, `RESOLVED`, `DISMISSED`, or `ALL`.
  * `page` (optional `int`, default `0`).
  * `size` (optional `int`, default `20`).
* **Description:** Retrieves paginated reconciliation issues with severity indicators, linked entity references, and resolution audit details.
* **Success `200 OK`:** Page of `ReconciliationIssueResponse` (`id`, `issueType`, `severity`, `status`, `sessionId`, `allocationId`, `studentId`, `roundId`, `details`, `correlationId`, `detectedAt`, `resolutionAction`, `resolvedBy`, `resolvedAt`, `resolutionNotes`).
* **Errors:** `401 Unauthorized`, `403 Forbidden`.

### `POST /api/tpo/scheduling/reconciliation/issues/{id}/resolve`
* **Role:** `ROLE_TPO`
* **Headers:**
  * `X-Correlation-ID` (optional `String`): Correlates resolution audit log with client session.
* **Payload:** `ResolveIssueRequest`:
  * `action` (required `String`): One of `FORCE_COMPLETE_SESSION`, `MARK_SESSION_ABSENT`, `RESET_SESSION_TO_SCHEDULED`, `CANCEL_ALLOCATION`, `DISMISS`.
  * `notes` (optional `String`): Explanatory reason recorded in the operational audit trail.
* **Description:** Applies an audited resolution to a reconciliation issue and synchronizes the target entity's state:
  * `FORCE_COMPLETE_SESSION`: Transitions stale/orphan session to `COMPLETED`.
  * `MARK_SESSION_ABSENT`: Transitions stale/orphan session to `ABSENT`.
  * `RESET_SESSION_TO_SCHEDULED`: Resets session to `SCHEDULED`, clearing start/check-in timestamps.
  * `CANCEL_ALLOCATION`: Cancels the associated scheduling allocation.
  * `DISMISS`: Marks the issue `DISMISSED` without state mutation when deemed benign.
  * **Architectural Invariant:** Zero mutation on `drive_round_results` table.
* **Success `200 OK`:** Updated `ReconciliationIssueResponse`.
* **Errors:** `400 Bad Request` (invalid repair action or target entity in wrong state), `404 Not Found`.

---

## 26. Offer Issuance Rules (Day 23: T45)

### `GET /api/tpo/offers/drives/{driveId}/selected-candidates`
* **Role:** `ROLE_TPO`
* **Description:** Identifies and returns all candidates who cleared the final evaluation round of the drive (highest `roundSequence` where the student has `status = 'QUALIFIED'` in `drive_round_results`). Includes student name, roll number, final round details, current offer status, and existing offer reference if already offered.
* **Success `200 OK`:** Array of `SelectedCandidateResponse`:
  * `studentId` (`Long`): Identifier of student user.
  * `studentName` (`String`): Candidate's full name.
  * `rollNumber` (`String`): Candidate's institutional roll number.
  * `finalRoundSequence` (`Integer`): Sequence number of the final evaluation round.
  * `finalRoundName` (`String`): Name of final round.
  * `offerStatus` (`String`): `NOT_OFFERED`, `ISSUED`, `ACCEPTED`, `REJECTED`, `DEFERRED`, `EXPIRED`, `WITHDRAWN`.
  * `existingOfferId` (`Long` or `null`).
  * `currentVersion` (`Integer` or `null`).
* **Errors:** `401 Unauthorized`, `403 Forbidden`, `404 Not Found` (drive not found or has no rounds).

### `POST /api/tpo/offers`
* **Role:** `ROLE_TPO`
* **Payload:** `IssueOfferRequest`:
  * `driveId` (required `Long`): Associated drive ID.
  * `studentId` (required `Long`): Candidate user ID.
  * `roleDesignation` (required `String`, max 150): Job designation / title.
  * `compensationText` (required `String`, max 255): CTC summary string (e.g., "₹14 LPA").
  * `ctcAmount` (optional `BigDecimal`): Numeric annual CTC figure.
  * `baseSalary` (optional `BigDecimal`): Base component.
  * `bonusAmount` (optional `BigDecimal`): Signing / performance bonus component.
  * `joiningLocation` (optional `String`, max 150): Work location.
  * `tentativeJoiningDate` (optional `LocalDate`): Expected date of joining.
  * `offerLetterText` (optional `String`): Extended offer letter stipulations and conditions.
  * `offerCategory` (optional `String`, default `REGULAR`).
  * `expiresAt` (required `LocalDateTime`, must be in future): Decision deadline.
  * `notes` (optional `String`): Internal creation notes.
* **Description:** Issues a formal placement offer to a qualified candidate.
  * **Business Rule 1 (Qualification Verification):** Verifies the student is `APPROVED` and has an explicit `QUALIFIED` record in `drive_round_results` for the final round of the drive. Non-qualified students are rejected with `400 Bad Request`.
  * **Business Rule 2 (Duplicate Active Offer Prevention):** Prevents duplicate active offers (`ISSUED` or `ACCEPTED`) for the same drive and student. Rejected with `409 Conflict`.
  * **Business Rule 3 (Informational Compensation Boundary):** Compensation figures and breakdowns are strictly informational; they never enforce multiplier policies or block student placement eligibility.
  * **Business Rule 4 (Audit Snapshots):** Initial terms are snapshotted in `placement_offer_history` with `version = 1`, `action = 'ISSUED'`, and `actor = TPO`.
  * **Business Rule 5 (Notification Dispatch):** Enqueues an in-app notification to the affected student upon transaction commit.
* **Success `201 Created`:** `OfferResponse` object.
* **Errors:** `400 Bad Request` (validation errors or student not qualified in final round), `409 Conflict` (duplicate active offer exists).

### `GET /api/tpo/offers`
* **Role:** `ROLE_TPO`
* **Query Params:**
  * `driveId` (optional `Long`): Filter offers by drive ID.
  * `status` (optional `String`, default `ALL`): Filter by offer status (`ISSUED`, `ACCEPTED`, `REJECTED`, `DEFERRED`, `EXPIRED`, `WITHDRAWN`, or `ALL`).
  * `page` (optional `int`, default `0`).
  * `size` (optional `int`, default `20`).
* **Description:** Retrieves paginated placement offers matching the query criteria.
* **Success `200 OK`:** Page of `OfferResponse`.
* **Errors:** `401 Unauthorized`, `403 Forbidden`.

### `GET /api/tpo/offers/{id}`
* **Role:** `ROLE_TPO`
* **Description:** Retrieves detailed terms and response metadata for a specific offer.
* **Success `200 OK`:** `OfferResponse`.
* **Errors:** `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.

### `GET /api/tpo/offers/{id}/history`
* **Role:** `ROLE_TPO`
* **Description:** Retrieves the complete, immutable revision and student response history for an offer.
* **Success `200 OK`:** Array of `OfferHistoryResponse` (`id`, `offerId`, `version`, `roleDesignation`, `compensationText`, `ctcAmount`, `status`, `action`, `actorUserId`, `actorRole`, `changeSummary`, `studentResponseNotes`, `createdAt`).
* **Errors:** `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.

---

## 27. Offer Response & Revision Workflows (Day 23: T46)

### `GET /api/student/offers`
* **Role:** `ROLE_STUDENT`
* **Description:** Retrieves all formal placement offers issued to the authenticated student across all campus drives.
  * **Security Perimeter:** Strictly isolated to the authenticated student's own records.
* **Success `200 OK`:** Array of `OfferResponse` with computed `isExpired` boolean.
* **Errors:** `401 Unauthorized`, `403 Forbidden`.

### `GET /api/student/offers/{id}`
* **Role:** `ROLE_STUDENT`
* **Description:** Retrieves single offer letter and terms for the authenticated student.
  * Returns `403 Forbidden` if the offer belongs to a different student.
* **Success `200 OK`:** `OfferResponse`.
* **Errors:** `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.

### `GET /api/student/offers/{id}/history`
* **Role:** `ROLE_STUDENT`
* **Description:** Retrieves revision and response history for the student's own offer.
  * Returns `403 Forbidden` if accessed by another student.
* **Success `200 OK`:** Array of `OfferHistoryResponse`.
* **Errors:** `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.

### `POST /api/student/offers/{id}/respond`
* **Role:** `ROLE_STUDENT`
* **Payload:** `OfferResponseRequest`:
  * `action` (required `String`): Must be `ACCEPT`, `REJECT`, or `DEFER`.
  * `offerVersion` (required `Integer`): Current version the student is responding to.
  * `notes` (optional `String`): Explanatory note or feedback.
* **Description:** Records the student's formal response to an issued placement offer.
  * **Ownership Invariant:** Verifies offer belongs to the authenticated student (`403 Forbidden` otherwise).
  * **Status & Expiry Invariant:** Can only respond to active offers with `status = 'ISSUED'`. Expired offers (`expiresAt < now()`) cannot be accepted and return `400 Bad Request`.
  * **Optimistic Concurrency / Version Invariant:** Verifies `offerVersion` matches `offer.version`. If terms were revised in flight, rejects with `409 Conflict` prompting the student to review updated terms.
  * **Status Transitions:** Sets `status` to `ACCEPTED`, `REJECTED`, or `DEFERRED`. Records `responseAt` timestamp and `responseNotes`.
  * **Audit Snapshot:** Records snapshot in `placement_offer_history` with `action = request.action()` and `actor = STUDENT`.
* **Success `200 OK`:** Updated `OfferResponse`.
* **Errors:** `400 Bad Request` (expired offer or invalid state), `403 Forbidden` (cross-student access), `404 Not Found`, `409 Conflict` (version mismatch).

### `PUT /api/tpo/offers/{id}/revise`
* **Role:** `ROLE_TPO`
* **Payload:** `ReviseOfferRequest`:
  * `roleDesignation` (required `String`, max 150).
  * `compensationText` (required `String`, max 255).
  * `ctcAmount` (optional `BigDecimal`).
  * `baseSalary` (optional `BigDecimal`).
  * `bonusAmount` (optional `BigDecimal`).
  * `joiningLocation` (optional `String`, max 150).
  * `tentativeJoiningDate` (optional `LocalDate`).
  * `offerLetterText` (optional `String`).
  * `offerCategory` (optional `String`, default `REGULAR`).
  * `expiresAt` (required `LocalDateTime`, must be in future).
  * `revisionReason` (required `String`): Mandatory audit explanation for the revision.
* **Description:** Revises an issued placement offer with new terms.
  * **Revision Workflow Rules:**
    1. Snapshots existing terms in `placement_offer_history` with `action = 'REVISED'` and `changeSummary = revisionReason`.
    2. Increments `version` (`version = version + 1`).
    3. Resets response requirement: sets `status = 'ISSUED'`, clears previous `responseAt` and `responseNotes`.
    4. Enqueues a notification only to the affected student informing them of the revised terms.
* **Success `200 OK`:** Updated `OfferResponse`.
* **Errors:** `400 Bad Request` (validation errors or missing revision reason), `404 Not Found`.

---

## 28. Offer Withdrawal & History (Day 24: T47)

### `POST /api/tpo/offers/{id}/withdraw`
* **Role:** `ROLE_TPO`
* **Payload:** `WithdrawOfferRequest`:
  * `withdrawalReason` (required `String`, `@NotBlank`): Mandatory audit justification for withdrawing the offer.
  * `confirmAcceptedWithdrawal` (optional `Boolean`, default `false`): Explicit confirmation checkbox required when withdrawing an already `ACCEPTED` offer.
* **Description:** Formally withdraws an issued, deferred, or accepted placement offer.
  * **Authorization Perimeter:** Strictly restricted to TPO users. Students attempting this endpoint are blocked with `403 Forbidden`.
  * **Pessimistic Concurrency Locking:** Acquires database row lock (`findByIdForUpdate`) to guarantee race-free execution against concurrent student responses, revisions, or expiry sweeps.
  * **Permitted State Transitions:** Permitted only when status is `ISSUED`, `DEFERRED`, or `ACCEPTED`. If already `WITHDRAWN`, `REJECTED`, or `EXPIRED`, the request is rejected with `409 Conflict`.
  * **Accepted Offer Safety Confirmation:** If offer status is `ACCEPTED`, `confirmAcceptedWithdrawal` must be `true`. If `false` or omitted, rejected with `409 Conflict` requiring explicit confirmation.
  * **Drive State Invariant:** Cannot withdraw offers for drives in `COMPLETED` or `CANCELLED` states (rejected with `409 Conflict`).
  * **Audit Snapshot & History:** Sets `status = 'WITHDRAWN'`, records `withdrawnAt` timestamp and `withdrawalReason`, and creates an immutable snapshot in `placement_offer_history` (`action = 'WITHDRAWN'`, `actorRole = 'TPO'`, `notes = withdrawalReason`).
  * **Notification Dispatch:** Enqueues an in-app notification to the affected student upon transaction commit.
* **Success `200 OK`:** Updated `OfferResponse` object with `status: "WITHDRAWN"`, populated `withdrawnAt`, and `withdrawalReason`.
* **Errors:** `400 Bad Request` (blank withdrawal reason), `401 Unauthorized`, `403 Forbidden` (student caller), `404 Not Found`, `409 Conflict` (terminal state, missing accepted confirmation, or completed drive).

---

## 29. Cross-Module Reconciliation & Drive Completion (Day 24: T48)

### `GET /api/tpo/drives/{driveId}/completion-readiness`
* **Role:** `ROLE_TPO`
* **Description:** Pre-completion reconciliation readiness audit that verifies cross-module consistency across drive lifecycle, evaluation rounds, candidate results, interview operational sessions, and placement offers.
  * **Readiness Evaluation Rules:**
    1. **Drive Lifecycle:** Drive must be active (`PUBLISHED`, `IN_PROGRESS`, or `CLOSED`). Cannot complete a `CANCELLED` drive.
    2. **Evaluation Rounds:** Drive must have at least 1 round configured, and all rounds must have published results with round status `COMPLETED`.
    3. **Candidate Evaluation Results:** Zero candidate results in `PENDING` status.
    4. **Reconciliation Review Queue:** Zero unresolved work items in `drive_review_work_items`.
    5. **Interview Sessions:** Zero active interview sessions (`SCHEDULED`, `CHECKED_IN`, `WAITING`, `IN_PROGRESS`). All sessions must have concluded (`COMPLETED`, `ABSENT`, or cancelled allocation).
    6. **Placement Offers:** Zero active `ISSUED` offers awaiting candidate response without expiry. All offers must have reached terminal decisions (`ACCEPTED`, `REJECTED`, `EXPIRED`, `WITHDRAWN`).
* **Success `200 OK`:** `DriveCompletionReadinessResponse`:
  ```json
  {
    "driveId": 4,
    "driveTitle": "Software Engineer Hire",
    "companyName": "Acme Corp",
    "driveStatus": "PUBLISHED",
    "canComplete": true,
    "blockingIssuesCount": 0,
    "warningIssuesCount": 0,
    "items": [
      {
        "category": "DRIVE",
        "name": "Drive Lifecycle State",
        "status": "PASSED",
        "message": "Drive is active (PUBLISHED) and eligible for completion.",
        "details": "Status: PUBLISHED"
      },
      {
        "category": "ROUNDS",
        "name": "Round Results Publication",
        "status": "PASSED",
        "message": "All 2 evaluation round(s) have published results.",
        "details": "All rounds completed in sequence."
      },
      {
        "category": "RESULTS",
        "name": "Pending Evaluation Results",
        "status": "PASSED",
        "message": "No pending evaluation results.",
        "details": "All student participant results have been evaluated."
      },
      {
        "category": "RESULTS",
        "name": "Result Reconciliation Review Queue",
        "status": "PASSED",
        "message": "Review queue is clear of unresolved discrepancies.",
        "details": "No outstanding result reconciliation work items."
      },
      {
        "category": "SCHEDULES",
        "name": "Active Interview Sessions",
        "status": "PASSED",
        "message": "All interview sessions are concluded or resolved.",
        "details": "No ongoing or waiting placement-day sessions."
      },
      {
        "category": "OFFERS",
        "name": "Pending Active Offers",
        "status": "PASSED",
        "message": "No unresolved active offers pending candidate response.",
        "details": "All issued offers have concluded or reached final decision."
      }
    ],
    "summary": {
      "totalApplications": 45,
      "totalRounds": 3,
      "finalQualifiedCandidates": 5,
      "totalOffers": 5,
      "acceptedOffers": 4,
      "rejectedOffers": 0,
      "deferredOffers": 0,
      "withdrawnOffers": 1,
      "expiredOffers": 0,
      "pendingOffers": 0
    }
  }
  ```
* **Errors:** `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.

### `POST /api/tpo/drives/{driveId}/complete`
* **Role:** `ROLE_TPO`
* **Payload:** `CompleteDriveRequest`:
  * `completionNotes` (optional `String`): Summary remarks or placement audit notes.
* **Description:** Concludes and freezes the placement drive after verifying all cross-module reconciliation checks pass cleanly.
  * **Idempotency Invariant:** If the drive is already `COMPLETED`, returns `200 OK` with the current drive completion readiness response without re-triggering transitions or throwing an error.
  * **Readiness Re-validation:** Evaluates all blocking criteria dynamically. If any blocking prerequisite is unsatisfied (`canComplete = false`), rejects execution with `409 Conflict` containing the list of blocking prerequisites.
  * **Atomic State Transition:** Sets `drive.status = 'COMPLETED'` and records an immutable lifecycle transition in `drive_lifecycle_audit_logs` (`event_type = 'COMPLETED'`, `from_status = previousStatus`, `to_status = 'COMPLETED'`).
  * **Drive Freezing & Mutation Lockout:** Once completed, subsequent destructive or mutable operations on the drive (draft updates, round configurations, offer issuance, offer revisions, offer withdrawals) are blocked with `409 Conflict`.
  * **Strict Architectural Invariant:** **Zero mutation on `drive_round_results`**. Interview operational states remain strictly decoupled from academic round outcomes.
* **Success `200 OK`:** `DriveCompletionReadinessResponse` with `driveStatus: "COMPLETED"`.
* **Errors:** `400 Bad Request` / `409 Conflict` (unresolved blocking prerequisites or invalid state), `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.


## 31. Actionable Dashboards (Day 25 / T49)

### `GET /api/student/dashboard/summary`
* **Role:** `ROLE_STUDENT`
* **Description:** Returns an indexed, high-performance aggregated operational summary for the authenticated student candidate. Summarizes profile completeness, verified academic standing, eligible drives with impending deadlines, upcoming interview schedules with next slot details, and active placement offers.
* **Success `200 OK`:**
  ```json
  {
    "profile": {
      "profileState": "SUBMITTED",
      "completenessPercentage": 100,
      "isComplete": true,
      "missingRequiredSections": [],
      "nextAction": "Profile ready for campus placements",
      "targetUrl": "/profile"
    },
    "academics": {
      "status": "VERIFIED",
      "statusLabel": "Verified by Placement Office",
      "hasPendingCorrection": false,
      "targetUrl": "/academics"
    },
    "activeDrives": {
      "eligibleCount": 3,
      "urgentDeadlineCount": 1,
      "targetUrl": "/drives"
    },
    "upcomingSchedule": {
      "count": 1,
      "nextInterview": {
        "allocationId": 10,
        "companyName": "Acme Corp",
        "roundName": "Technical Interview",
        "startTime": "2026-11-01T10:00:00",
        "endTime": "2026-11-01T11:00:00",
        "roomName": "Room 101",
        "panelName": "Panel Alpha",
        "targetUrl": "/schedules"
      },
      "targetUrl": "/schedules"
    },
    "offers": {
      "pendingCount": 1,
      "acceptedCount": 0,
      "hasExpiringSoon": false,
      "nextExpiry": "2026-11-10T18:00:00",
      "targetUrl": "/offers"
    }
  }
  ```
* **Errors:** `401 Unauthorized` / `403 Forbidden` (if role is not STUDENT or unauthenticated).

### `GET /api/tpo/dashboard/summary`
* **Role:** `ROLE_TPO`
* **Description:** Returns an indexed, high-performance aggregated mission-control summary for TPO administrators. Summarizes pending student account approvals, academic verification/correction reviews, campus drive drafts & active pipelines, operational reliability failed-work items, placement offers pending candidate decision, and active placement-day operations board sessions.
* **Success `200 OK`:**
  ```json
  {
    "accountApprovals": {
      "pendingCount": 12,
      "actionLabel": "Review 12 pending student accounts",
      "targetUrl": "/admin/students?state=pending"
    },
    "academicReviews": {
      "pendingVerificationCount": 8,
      "pendingCorrectionCount": 2,
      "totalPendingCount": 10,
      "actionLabel": "Review 10 pending academic submissions",
      "targetUrl": "/admin/academics?status=SUBMITTED"
    },
    "drives": {
      "activePublishedCount": 4,
      "draftsCount": 2,
      "completedCount": 1,
      "actionLabel": "2 draft drives awaiting publication",
      "targetUrl": "/tpo/drive-drafts"
    },
    "reliability": {
      "openIssuesCount": 3,
      "hasActionRequired": true,
      "actionLabel": "Resolve 3 operational scheduling issues",
      "targetUrl": "/tpo/failed-work?status=OPEN"
    },
    "offers": {
      "pendingDecisionCount": 5,
      "acceptedCount": 15,
      "withdrawnCount": 1,
      "actionLabel": "5 active offers awaiting candidate decision",
      "targetUrl": "/tpo/offers?status=ISSUED"
    },
    "operations": {
      "activeSessionsCount": 6,
      "completedSessionsCount": 20,
      "actionLabel": "6 interview sessions active today",
      "targetUrl": "/tpo/placement-day"
    }
  }
  ```
* **Errors:** `401 Unauthorized` / `403 Forbidden` (if role is not TPO or unauthenticated).
