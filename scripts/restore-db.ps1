<#
.SYNOPSIS
    Automated database restore rehearsal and verification script for PlacementDesk (T57).

.DESCRIPTION
    Restores a MySQL dump into an isolated database (default: placementdesk_rehearsal),
    verifies SHA-256 integrity, executes post-restore job suppression to prevent
    notification spam, and validates core entity counts against the backup manifest.
    Includes strict, unconditional safety guards to prevent overwriting live or system databases.

.PARAMETER BackupFilePath
    Path to the .sql dump file to restore.

.PARAMETER ManifestFilePath
    Optional path to the .manifest.json file for automated row-count validation.

.PARAMETER TargetDbName
    Target database name (default: placementdesk_rehearsal).

.PARAMETER ContainerName
    Docker container name running MySQL (default: placementdesk-mysql).

.PARAMETER DbUser
    MySQL username (default: placementdesk).

.PARAMETER DbPassword
    MySQL password (default: placementdesk_local).

.PARAMETER RootPassword
    MySQL root password for provisioning target database grants (default: root_local_only).

.PARAMETER RunSuppression
    Whether to execute post-restore job suppression rules (default: $true).
#>

param(
    [Parameter(Mandatory=$true)]
    [string]$BackupFilePath,

    [string]$ManifestFilePath = "",
    [string]$TargetDbName = "placementdesk_rehearsal",
    [string]$ContainerName = "placementdesk-mysql",
    [string]$DbUser = "placementdesk",
    [string]$DbPassword = "placementdesk_local",
    [string]$RootPassword = "root_local_only",
    [bool]$RunSuppression = $true
)

$ErrorActionPreference = "Stop"

if (!(Test-Path -Path $BackupFilePath)) {
    throw "Backup file not found: $BackupFilePath"
}

# ============================================================================
# SAFETY GUARDS & VALIDATION (Enforced BEFORE executing any DROP or CREATE DDL)
# ============================================================================

# Safety Guard 1: Validate database identifier format
if ($TargetDbName -notmatch '^[a-zA-Z0-9_]+$') {
    throw "SAFETY REFUSAL: Target database name '$TargetDbName' is invalid. Only alphanumeric characters and underscores are permitted."
}

# Safety Guard 2: Block MySQL system schemas
$SystemDatabases = @("mysql", "information_schema", "performance_schema", "sys")
if ($SystemDatabases -contains $TargetDbName.ToLower()) {
    throw "SAFETY REFUSAL: Target database '$TargetDbName' is a protected MySQL system schema. Restoring into system schemas is strictly prohibited."
}

# Safety Guard 3: Permanently refuse primary or live production databases (no overrides)
$ProtectedLiveDatabases = @("placementdesk", "placementdesk_prod", "placementdesk_production", "placementdesk_live")
if ($ProtectedLiveDatabases -contains $TargetDbName.ToLower()) {
    throw "SAFETY REFUSAL: Target database '$TargetDbName' is an active primary or production database! Overwriting protected databases is permanently prohibited. For rehearsals and recovery verification, always target an isolated database such as 'placementdesk_rehearsal'."
}

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " PlacementDesk Database Restore Rehearsal (T57)" -ForegroundColor Cyan
Write-Host " Source Dump : $BackupFilePath" -ForegroundColor Cyan
Write-Host " Target DB   : $TargetDbName" -ForegroundColor Cyan
Write-Host " Container   : $ContainerName" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Verify Checksum if Manifest Provided
if ($ManifestFilePath -and (Test-Path $ManifestFilePath)) {
    Write-Host "[1/5] Verifying backup checksum against manifest..." -ForegroundColor Yellow
    $Manifest = Get-Content $ManifestFilePath | ConvertFrom-Json
    $ActualHash = (Get-FileHash -Path $BackupFilePath -Algorithm SHA256).Hash
    if ($Manifest.ChecksumSHA256 -ne $ActualHash) {
        throw "Checksum mismatch! Expected $($Manifest.ChecksumSHA256) but found $ActualHash"
    }
    Write-Host "  -> Checksum verified: $ActualHash" -ForegroundColor Green
} else {
    Write-Host "[1/5] Computing backup checksum..." -ForegroundColor Yellow
    $ActualHash = (Get-FileHash -Path $BackupFilePath -Algorithm SHA256).Hash
    Write-Host "  -> SHA-256: $ActualHash" -ForegroundColor Green
}

# 2. Provision Fresh Isolated Rehearsal Database
Write-Host "[2/5] Provisioning fresh clean target database '$TargetDbName'..." -ForegroundColor Yellow
$DropAndCreateSql = "DROP DATABASE IF EXISTS $TargetDbName; CREATE DATABASE $TargetDbName CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; GRANT ALL PRIVILEGES ON $TargetDbName.* TO '$DbUser'@'%'; FLUSH PRIVILEGES;"
& docker exec -e "MYSQL_PWD=$RootPassword" $ContainerName mysql -uroot -e "$DropAndCreateSql"
if ($LASTEXITCODE -ne 0) {
    throw "Database provisioning failed with exit code $LASTEXITCODE!"
}
Write-Host "  -> Database '$TargetDbName' created cleanly with permissions granted to '$DbUser'." -ForegroundColor Green

# 3. Stream SQL Dump into Target Database with Failure Trapping & Safe Cleanup
Write-Host "[3/5] Restoring SQL dump into '$TargetDbName'..." -ForegroundColor Yellow
try {
    Get-Content -Path $BackupFilePath -Raw | & docker exec -i -e "MYSQL_PWD=$DbPassword" $ContainerName mysql "-u$DbUser" $TargetDbName
    if ($LASTEXITCODE -ne 0) {
        throw "MySQL import process returned non-zero exit code: $LASTEXITCODE"
    }
    Write-Host "  -> SQL dump restored successfully into '$TargetDbName'." -ForegroundColor Green
} catch {
    Write-Host "  -> CRITICAL: MySQL import failed: $_" -ForegroundColor Red
    # Safely clean up partially restored isolated target database (never touch protected databases)
    if ($ProtectedLiveDatabases -notcontains $TargetDbName.ToLower() -and $SystemDatabases -notcontains $TargetDbName.ToLower()) {
        Write-Host "  -> Safely cleaning up failed partial database '$TargetDbName'..." -ForegroundColor Yellow
        & docker exec -e "MYSQL_PWD=$RootPassword" $ContainerName mysql -uroot -e "DROP DATABASE IF EXISTS $TargetDbName;"
    }
    throw "MySQL import operation failed with non-zero exit code! Partial database was cleaned up. Restore aborted."
}

# 4. Execute Post-Restore Job Suppression & Lease Reset Rules
if ($RunSuppression) {
    Write-Host "[4/5] Executing post-restore job suppression & lease reset rules..." -ForegroundColor Yellow
    $SuppressionScriptPath = "scripts/post-restore-suppression.sql"
    if (Test-Path $SuppressionScriptPath) {
        Get-Content -Path $SuppressionScriptPath -Raw | & docker exec -i -e "MYSQL_PWD=$DbPassword" $ContainerName mysql "-u$DbUser" $TargetDbName
        if ($LASTEXITCODE -ne 0) {
            throw "Post-restore suppression execution failed with exit code $LASTEXITCODE!"
        }
        Write-Host "  -> Post-restore suppression executed. Orphaned leases and stale pending jobs suppressed." -ForegroundColor Green
    } else {
        Write-Warning "Suppression script not found at $SuppressionScriptPath"
    }
} else {
    Write-Host "[4/5] Post-restore suppression skipped by parameter." -ForegroundColor Gray
}

# 5. Validate Restored Data Integrity
Write-Host "[5/5] Validating restored entity row counts..." -ForegroundColor Yellow

$Tables = @(
    "users",
    "roles",
    "student_profiles",
    "academic_records",
    "student_resume_versions",
    "student_resume_selections",
    "companies",
    "drive_drafts",
    "drive_criteria_snapshots",
    "drive_applications",
    "drive_rounds",
    "drive_round_results",
    "interview_panels",
    "interview_rooms",
    "interview_allocations",
    "placement_offers",
    "job_queue",
    "flyway_schema_history"
)

$AllPassed = $true
foreach ($Table in $Tables) {
    $Query = "SELECT COUNT(*) FROM $Table;"
    $RestoredCount = [int](& docker exec -e "MYSQL_PWD=$DbPassword" $ContainerName mysql "-u$DbUser" -s -N $TargetDbName -e "$Query").Trim()

    if ($Manifest -and $Manifest.RowCounts.$Table -ne $null) {
        $ExpectedCount = [int]$Manifest.RowCounts.$Table
        if ($RestoredCount -eq $ExpectedCount) {
            Write-Host "  [OK] $Table : $RestoredCount rows (exact match)" -ForegroundColor Green
        } else {
            Write-Host "  [FAIL] $Table : Expected $ExpectedCount, got $RestoredCount" -ForegroundColor Red
            $AllPassed = $false
        }
    } else {
        Write-Host "  [INFO] $Table : $RestoredCount rows" -ForegroundColor Cyan
    }
}

if (!$AllPassed) {
    throw "Verification failed: row counts do not match manifest!"
}

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " Restore rehearsal successful! Database is verified and ready." -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
