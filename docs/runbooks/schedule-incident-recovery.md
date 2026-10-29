# PlacementDesk Runbook — Scheduling Incident Recovery (T44)

## Overview & Scope

This runbook establishes standard operating procedures for detecting, diagnosing, and resolving scheduling and interview session inconsistencies during campus placement operations.

All reconciliation anomalies are detected continuously by the background reconciliation worker (`SchedulingReconciliationService`, cron: every 15 minutes) or on-demand via the TPO Failed-Work Queue (`/tpo/failed-work`).

---

## 1. Safety Invariants & Architectural Boundaries

1. **Strict Decoupling from `drive_round_results`**:
   - Scheduling reconciliation and interview session transitions **must never mutate, overwrite, or delete** candidate scores, qualification outcomes, or evaluation versions in `drive_round_results`.
   - Results evaluation and scheduling reconciliation operate under completely segregated bounded contexts.

2. **Full Auditability**:
   - Every repair action requires an authenticated TPO actor (`resolved_by`), timestamp (`resolved_at`), and justification (`resolution_notes`).
   - Every repair is traceable end-to-end via the distributed `X-Correlation-ID` header and stored `correlation_id`.

3. **No Destructive Hard Deletes**:
   - Inconsistent records are transitioned into terminal or repaired states (`CANCELLED`, `COMPLETED`, `ABSENT`, `SCHEDULED`). Raw database rows are never deleted.

---

## 2. Inconsistency Categories & Detection Criteria

### Category A: `STALE_IN_PROGRESS_SESSION` (Severity: HIGH)
- **Condition**: An interview session has remained in the `IN_PROGRESS` state longer than the stale threshold (default: 90 minutes) without being transitioned to `COMPLETED` or `ABSENT`.
- **Root Causes**: Panel interviewer closed laptop without clicking Complete; student disconnected prematurely; network drop during placement rush.
- **Repair Actions**:
  - `FORCE_COMPLETE_SESSION`: Marks session `COMPLETED`, sets `completed_at = NOW()`, records resolution notes.
  - `MARK_SESSION_ABSENT`: Marks session `ABSENT`, sets `completed_at = NOW()`, records candidate as non-attending.
  - `RESET_SESSION_TO_SCHEDULED`: Resets session back to `SCHEDULED`, clears `started_at` to allow the interview to be restarted or rescheduled.
  - `DISMISS`: Acknowledges the prolonged session as legitimate (e.g. multi-part technical assessment).

### Category B: `ORPHAN_SESSION` (Severity: CRITICAL)
- **Condition**: An interview session is in an active non-terminal state (`SCHEDULED`, `CHECKED_IN`, `WAITING`, `IN_PROGRESS`), but its referenced `scheduling_allocation` is marked `CANCELLED` or no longer exists.
- **Root Causes**: Allocation was cancelled by TPO while session was concurrently checked in or waiting in queue.
- **Repair Actions**:
  - `FORCE_COMPLETE_SESSION`: Finalizes the session if interview actually concluded.
  - `MARK_SESSION_ABSENT`: Marks session `ABSENT` to terminate the active queue state.
  - `DISMISS`: Marks issue dismissed if allocation status discrepancy has already been resolved manually.

### Category C: `INVALID_PARTICIPANT_SCHEDULE` (Severity: HIGH)
- **Condition**: A student has a published or scheduled interview allocation, but their student account is not `APPROVED` (e.g. suspended, deactivated, unverified) OR the student failed a prerequisite earlier round in the same placement drive.
- **Root Causes**: Candidate disqualified retroactively after schedule was published; student account deactivated due to disciplinary action.
- **Repair Actions**:
  - `CANCEL_ALLOCATION`: Cancels the allocation, marks `cancelled_at = NOW()`, records cancellation audit notes.
  - `DISMISS`: Dismisses if student eligibility exception was granted by college placement dean.

---

## 3. Diagnostic SQL Queries

Connect to the application database (e.g., local port `3307`, schema `placementdesk`):

```sql
-- 1. Check all open reconciliation issues
SELECT id, issue_type, severity, session_id, allocation_id, student_id, round_id,
       details, correlation_id, detected_at
FROM scheduling_reconciliation_issues
WHERE status = 'OPEN'
ORDER BY detected_at DESC;

-- 2. Inspect sessions running longer than 90 minutes
SELECT s.id, s.allocation_id, s.round_id, s.student_id, s.state, s.started_at,
       TIMESTAMPDIFF(MINUTE, s.started_at, NOW()) AS elapsed_minutes
FROM interview_sessions s
WHERE s.state = 'IN_PROGRESS'
  AND s.started_at <= DATE_SUB(NOW(), INTERVAL 90 MINUTE);

-- 3. Inspect orphan sessions linked to cancelled allocations
SELECT s.id AS session_id, s.state AS session_state,
       a.id AS allocation_id, a.status AS allocation_status
FROM interview_sessions s
JOIN scheduling_allocations a ON s.allocation_id = a.id
WHERE s.state IN ('SCHEDULED', 'CHECKED_IN', 'WAITING', 'IN_PROGRESS')
  AND a.status = 'CANCELLED';

-- 4. Inspect schedules allocated to disqualified / inactive students
SELECT a.id AS allocation_id, a.student_id, a.round_id, a.status,
       u.account_state, u.email
FROM scheduling_allocations a
JOIN users u ON a.student_id = u.id
WHERE a.status IN ('CONFIRMED', 'PUBLISHED')
  AND u.account_state != 'APPROVED';

-- 5. Review historical reconciliation audit log
SELECT id, issue_type, status, resolution_action, resolved_by, resolved_at, resolution_notes
FROM scheduling_reconciliation_issues
WHERE status IN ('RESOLVED', 'DISMISSED')
ORDER BY resolved_at DESC
LIMIT 50;
```

---

## 4. TPO UI Operational Procedure

1. **Navigate to Failed-Work Queue**:
   - Access: `/tpo/failed-work` or click **Reliability Queue** in the sidebar navigation or **Reliability Review** button on the Placement-Day Board.
2. **Review Open Issues**:
   - The summary counters indicate total `OPEN`, `RESOLVED`, and `DISMISSED` issues.
   - Severity tags highlight `CRITICAL`, `HIGH`, `MEDIUM`, and `LOW` issues.
3. **Execute Resolution Action**:
   - Click the corresponding action button on an issue card (e.g., `Complete Session`, `Mark Absent`, `Cancel Allocation`, or `Dismiss`).
   - A modal prompt will appear requiring explicit operator confirmation and mandatory audit notes.
   - Enter a concise reason (e.g., *"Student confirmed completed offline with interviewer Panel A"* or *"Candidate withdrawn by TPO"*).
   - Click **Confirm Resolution**.
4. **Trigger On-Demand Scan**:
   - To immediately verify resolution or scan outside the 15-minute cron interval, adjust the stale threshold dropdown if necessary and click **Run Scan**.

---

## 5. API Resolution Procedure (Headless / Emergency)

When operating via automated pipelines or CLI curl:

```bash
# 1. Trigger manual reconciliation scan
curl -X POST "http://localhost:8080/api/tpo/scheduling/reconciliation/run?staleMinutes=90" \
  -H "Cookie: jwt=<TPO_AUTH_TOKEN>" \
  -H "X-Correlation-ID: incident-recovery-$(date +%s)"

# 2. Fetch open issues
curl -X GET "http://localhost:8080/api/tpo/scheduling/reconciliation/issues?status=OPEN&page=0&size=20" \
  -H "Cookie: jwt=<TPO_AUTH_TOKEN>"

# 3. Resolve issue #42
curl -X POST "http://localhost:8080/api/tpo/scheduling/reconciliation/issues/42/resolve" \
  -H "Content-Type: application/json" \
  -H "Cookie: jwt=<TPO_AUTH_TOKEN>" \
  -H "X-Correlation-ID: incident-recovery-$(date +%s)" \
  -d '{
    "action": "FORCE_COMPLETE_SESSION",
    "notes": "Emergency resolution during network outage; verified with panel lead"
  }'
```

---

## 6. Post-Incident Verification Checklist

- [ ] All target issues in `scheduling_reconciliation_issues` have status `RESOLVED` or `DISMISSED`.
- [ ] No remaining `IN_PROGRESS` sessions exceed the 90-minute stale threshold.
- [ ] Placement-Day Board (`/tpo/placement-day`) displays refreshed session statuses without orphan locks.
- [ ] `drive_round_results` table remains completely untouched and verified.
- [ ] Audit logs reflect accurate `resolved_by` and correlation IDs.
