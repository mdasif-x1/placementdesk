# PlacementDesk: Database Backup, Restore Rehearsal & Job Suppression Runbook

## 1. Executive Summary and Disaster Recovery Objectives

PlacementDesk manages critical college placement records, student academic verifications, interview allocations, and company offers. A disaster recovery procedure must guarantee:
1. **Zero Silent Data Loss**: Complete ACID-consistent database state preservation across relational boundaries.
2. **Spam & Inconsistency Suppression**: Restoring a database backup must **never** trigger historical background jobs or duplicate email notifications for past placement events.
3. **Cross-Service Storage Alignment**: Metadata in MySQL (`student_resume_versions`) must stay reconciled with private Supabase object storage.

### Recovery Objectives (Targets)
- **Target Recovery Point Objective (RPO)**: < 1 hour (via automated scheduled dumps + binary logs in managed environments).
- **Target Recovery Time Objective (RTO)**: < 15 minutes (automated script-driven restore into clean target database; local rehearsal measured at < 15 seconds for 600+ records).

---

## 2. Backup Architecture & Manifest Generation

### 2.1 Non-Blocking ACID Consistent MySQL Dump
PlacementDesk employs `mysqldump` with transactional snapshot isolation to ensure zero table locks and zero downtime for active users:

```bash
mysqldump \
  --single-transaction \
  --quick \
  --routines \
  --triggers \
  --hex-blob \
  --no-tablespaces \
  --default-character-set=utf8mb4 \
  placementdesk
```

#### Why these parameters matter:
- `--single-transaction`: Sets isolation level to `REPEATABLE READ` before dumping. InnoDB guarantees a point-in-time consistent view without locking tables or blocking concurrent read/write traffic.
- `--quick`: Forces `mysqldump` to stream rows row-by-row rather than buffering entire tables in RAM, preventing JVM/host out-of-memory errors on large datasets.
- `--routines --triggers`: Backs up stored procedures and triggers.
- `--hex-blob`: Dumps binary columns (`BINARY`, `VARBINARY`, `BLOB`) in hexadecimal notation to prevent character set corruption.
- `--no-tablespaces`: Prevents requiring unnecessary `PROCESS` privilege on MySQL 8.0/8.4+.

### 2.2 Automated Backup Command (`scripts/backup-db.ps1`)
To execute a local or operational backup:
```powershell
powershell -ExecutionPolicy Bypass -File scripts/backup-db.ps1 `
  -ContainerName "<mysql-container-name>" `
  -DbUser "<db-user>" `
  -DbPassword "<db-password>" `
  -DbName "placementdesk" `
  -OutputDir "<backup-output-directory>"
```

### 2.3 Artifacts Produced
Each backup produces three correlated artifacts:
1. **Database Dump (`.sql`)**: Complete SQL schema and data export.
2. **Cryptographic Checksum (`.manifest.json`)**: Contains SHA-256 integrity hash, byte count, timestamp, and an exact table-by-table row count ledger.
3. **Resume Reference Manifest (`.csv`)**: Export of `student_resume_versions` metadata (`id`, `storage_key`, `checksum_sha256`, `size_bytes`) for storage reconciliation.

---

## 3. Local Restore Rehearsal & Safety Guards

Restoring into a fresh database validates that the dump is uncorrupted, migrations can boot, and data is completely intact.

### 3.1 Restore Safety Architecture
The restore script (`scripts/restore-db.ps1`) enforces multi-layer safety guards **prior to executing any DDL statement**:
1. **Identifier Format Guard**: Target database name must strictly match `^[a-zA-Z0-9_]+$`.
2. **System Schema Protection**: Blocks restoring into protected system schemas (`mysql`, `information_schema`, `performance_schema`, `sys`).
3. **Configured Database Overwrite Refusal**: Permanently blocks targeting specific known primary and production database names (`placementdesk`, `placementdesk_prod`, `placementdesk_production`, `placementdesk_live`) using case-insensitive matching (`.ToLower()`). Overwriting these protected names is refused unconditionally with no command-line override switch.
4. **Deterministic Exit Codes**: Checks native process execution and terminates immediately if `mysql` import or post-suppression exits non-zero.

> [!WARNING]
> **Safety Scope & Operational Responsibility:**
> While `scripts/restore-db.ps1` prevents accidental drops against the four hardcoded primary database names, it does **not** protect against custom unlisted production database aliases, alternate RDS/Cloud endpoints, or environment connection misconfigurations. Furthermore, executing against `placementdesk_rehearsal` executes `DROP DATABASE IF EXISTS placementdesk_rehearsal`. Operators must always independently verify:
> 1. Target database identifier and host connection.
> 2. Backup file and cryptographic manifest checksum (`.manifest.json`).
> 3. Intended restore environment (local container vs cloud instance).
> 4. Backup manifest entity row counts prior to resuming traffic.

### 3.2 Step-by-Step Restore Command (`scripts/restore-db.ps1`)
```powershell
powershell -ExecutionPolicy Bypass -File scripts/restore-db.ps1 `
  -BackupFilePath "<backup-output-directory>/placementdesk_backup_<timestamp>.sql" `
  -ManifestFilePath "<backup-output-directory>/placementdesk_manifest_<timestamp>.json" `
  -TargetDbName "placementdesk_rehearsal" `
  -ContainerName "<mysql-container-name>" `
  -RunSuppression $true
```

### 3.3 Execution Phases
1. **Pre-Flight Safety Validation**: Validates database name format, ensures it is not a system schema or protected primary database, and checks backup file existence.
2. **Integrity Verification**: Computes the SHA-256 hash of the `.sql` dump and compares it against the manifest.
3. **Clean Target Provisioning**: Drops and creates target database (`placementdesk_rehearsal`) with `utf8mb4_unicode_ci` and grants full permissions to `$DbUser`.
4. **SQL Streaming**: Streams the dump into the target database, trapping non-zero exit codes.
5. **Post-Restore Job Suppression**: Automatically runs `scripts/post-restore-suppression.sql` inside an atomic transaction.
6. **Row Count Reconciliation**: Queries every core table and compares the restored row count against the backup manifest.

---

## 4. Post-Restore Job Suppression & Worker Lease Reset

### 4.1 The Disaster Scenario Without Suppression
If a database backup captured at 10:00 AM is restored at 3:00 PM:
- 50 `PENDING` notification jobs scheduled between 10:00 AM and 3:00 PM would immediately be picked up by background workers upon application startup.
- Students would receive stale alerts: "Your interview in Room 204 starts in 15 minutes" for interviews that took place hours or days ago.
- In-flight `RUNNING` worker leases captured during the dump would remain locked under dead worker tokens, causing deadlocks.

### 4.2 SQL Suppression Rules (`scripts/post-restore-suppression.sql`)
The post-restore script executes defensive operations within an atomic transaction:

```sql
START TRANSACTION;

-- Step 1: Clear orphaned active worker leases
UPDATE job_queue
SET
    status = 'FAILED',
    locked_until = NULL,
    locked_by = NULL,
    last_error = 'SUPPRESSED_AFTER_DATABASE_RESTORE: Orphaned worker lease cleared during recovery',
    updated_at = CURRENT_TIMESTAMP(6)
WHERE status = 'RUNNING'
   OR locked_until IS NOT NULL;

-- Step 2: Suppress stale historical pending jobs
UPDATE job_queue
SET
    status = 'FAILED',
    locked_until = NULL,
    locked_by = NULL,
    last_error = 'SUPPRESSED_AFTER_DATABASE_RESTORE: Stale job suppressed to prevent notification spam',
    updated_at = CURRENT_TIMESTAMP(6)
WHERE status = 'PENDING'
  AND run_after <= CURRENT_TIMESTAMP(6);

-- Step 3: Expire unconsumed historical password reset tokens
UPDATE password_reset_tokens
SET used_at = CURRENT_TIMESTAMP(6)
WHERE used_at IS NULL
  AND expires_at <= CURRENT_TIMESTAMP(6);

COMMIT;
```

---

## 5. Supabase Storage Reconciliation

PlacementDesk stores private resume PDFs in Supabase object storage (`resumes/{studentProfileId}/{uuid}.pdf`) while tracking metadata in MySQL (`student_resume_versions`).

### 5.1 Storage Reconciliation Audit (`scripts/reconcile-storage.ps1`)
To audit storage alignment after restore:
```powershell
powershell -ExecutionPolicy Bypass -File scripts/reconcile-storage.ps1 `
  -DbName "placementdesk_rehearsal" `
  -ReportPath "<report-output-directory>/storage-reconciliation-report.json"
```

### 5.2 Status Classification Clarity
The reconciliation script outputs unambiguous audit statuses:
- `LOCAL_METADATA_VALIDATED_REMOTE_STORAGE_NOT_QUERIED`: Local key patterns, SHA-256 formats, and byte bounds were validated without querying remote Supabase object endpoints.
- `FORMAT_DISCREPANCIES_DETECTED`: Non-standard storage key patterns or invalid checksums found in database metadata.
- `MISSING_STORAGE_OBJECTS_DETECTED`: Live HEAD request to storage bucket returned 404 for a metadata row.
- `FULLY_RECONCILED`: Live storage was actively audited and all files match database records.

---

## 6. Pre-Release & Disaster Recovery Checklists

### 6.1 Pre-Release Backup Checklist
- [ ] Run `scripts/backup-db.ps1` before initiating any production deployment or major migration.
- [ ] Verify SHA-256 checksum in generated manifest.
- [ ] Confirm row counts in manifest match live database state.
- [ ] Archive the `.sql` dump and `.manifest.json` in off-site durable storage (e.g., S3/GCS glacier or secure artifact vault).

### 6.2 Post-Restore Verification Checklist
- [ ] Target database restored and Flyway schema history verified at current migration rank (`V34`).
- [ ] Core entity counts match manifest (`users`, `student_profiles`, `drive_applications`, `placement_offers`).
- [ ] `scripts/post-restore-suppression.sql` executed: zero orphaned locks, all stale jobs marked `FAILED`.
- [ ] Storage reconciliation executed: report saved with clear status (`LOCAL_METADATA_VALIDATED_REMOTE_STORAGE_NOT_QUERIED` or `FULLY_RECONCILED`).
- [ ] Backend boots successfully and connects to restored database with health probes returning `UP`.
- [ ] TPO dashboard loads and reports correct placement and drive summaries.
- [ ] Drop temporary rehearsal database (`placementdesk_rehearsal`) once verification is complete.
