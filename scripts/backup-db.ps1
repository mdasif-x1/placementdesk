<#
.SYNOPSIS
    Automated non-blocking database backup and manifest generator for PlacementDesk (T57).

.DESCRIPTION
    Creates an ACID-consistent snapshot of the PlacementDesk MySQL database using
    mysqldump with transaction isolation (--single-transaction), routines, triggers,
    and UTF-8 character encoding. Also produces a cryptographic integrity checksum
    and a table row-count manifest alongside resume storage references.

.PARAMETER ContainerName
    Docker container name running MySQL (default: placementdesk-mysql).

.PARAMETER DbUser
    MySQL username (default: placementdesk).

.PARAMETER DbPassword
    MySQL password (default: placementdesk_local).

.PARAMETER DbName
    Database name to dump (default: placementdesk).

.PARAMETER OutputDir
    Directory where the dump and manifest will be stored (default: scratch/backups).
#>

param(
    [string]$ContainerName = "placementdesk-mysql",
    [string]$DbUser = "placementdesk",
    [string]$DbPassword = "placementdesk_local",
    [string]$DbName = "placementdesk",
    [string]$OutputDir = "scratch/backups"
)

$ErrorActionPreference = "Stop"

$Timestamp = (Get-Date).ToString("yyyyMMdd_HHmmss")
$BackupFileName = "${DbName}_backup_${Timestamp}.sql"
$ManifestFileName = "${DbName}_manifest_${Timestamp}.json"
$ResumeManifestFileName = "${DbName}_resumes_${Timestamp}.csv"

if (!(Test-Path -Path $OutputDir)) {
    New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
}

$BackupFilePath = Join-Path $OutputDir $BackupFileName
$ManifestFilePath = Join-Path $OutputDir $ManifestFileName
$ResumeManifestFilePath = Join-Path $OutputDir $ResumeManifestFileName

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " PlacementDesk Database Backup (T57 Rehearsal)" -ForegroundColor Cyan
Write-Host " Database  : $DbName" -ForegroundColor Cyan
Write-Host " Container : $ContainerName" -ForegroundColor Cyan
Write-Host " Timestamp : $Timestamp" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Execute ACID-Consistent MySQL Dump
Write-Host "[1/4] Running mysqldump with --single-transaction --quick --routines --triggers --no-tablespaces..." -ForegroundColor Yellow

$DumpArgs = @(
    "exec",
    "-e", "MYSQL_PWD=$DbPassword",
    $ContainerName,
    "mysqldump",
    "-u$DbUser",
    "--no-tablespaces",
    "--single-transaction",
    "--quick",
    "--routines",
    "--triggers",
    "--hex-blob",
    "--default-character-set=utf8mb4",
    $DbName
)

& docker $DumpArgs | Out-File -FilePath $BackupFilePath -Encoding utf8

if (!(Test-Path $BackupFilePath) -or ((Get-Item $BackupFilePath).Length -lt 1024)) {
    throw "Backup failed or generated file is smaller than 1KB: $BackupFilePath"
}

$FileSizeKB = [math]::Round(((Get-Item $BackupFilePath).Length / 1KB), 2)
Write-Host "  -> Backup generated successfully ($FileSizeKB KB): $BackupFilePath" -ForegroundColor Green

# 2. Compute SHA-256 Checksum
Write-Host "[2/4] Generating SHA-256 integrity checksum..." -ForegroundColor Yellow
$Checksum = (Get-FileHash -Path $BackupFilePath -Algorithm SHA256).Hash
Write-Host "  -> SHA-256: $Checksum" -ForegroundColor Green

# 3. Query Core Table Row Counts for Verification Manifest
Write-Host "[3/4] Gathering row count manifest for verification..." -ForegroundColor Yellow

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

$ManifestRows = @{}
foreach ($Table in $Tables) {
    $Query = "SELECT COUNT(*) FROM $Table;"
    $CountVal = (& docker exec -e "MYSQL_PWD=$DbPassword" $ContainerName mysql "-u$DbUser" -s -N $DbName -e "$Query").Trim()
    $ManifestRows[$Table] = [int]$CountVal
}

$ManifestObject = [PSCustomObject]@{
    DatabaseName   = $DbName
    BackupFile     = $BackupFileName
    GeneratedAt    = (Get-Date).ToString("o")
    ChecksumSHA256 = $Checksum
    FileSizeBytes  = (Get-Item $BackupFilePath).Length
    RowCounts      = $ManifestRows
}

$ManifestObject | ConvertTo-Json -Depth 4 | Out-File -FilePath $ManifestFilePath -Encoding utf8
Write-Host "  -> Manifest saved: $ManifestFilePath" -ForegroundColor Green

# 4. Export Resume Storage Metadata for Cross-Service Storage Reconciliation
Write-Host "[4/4] Exporting resume storage reference metadata..." -ForegroundColor Yellow
$ResumeQuery = "SELECT id, student_profile_id, version_number, storage_key, checksum_sha256, size_bytes, original_file_name, created_at FROM student_resume_versions ORDER BY id ASC;"
$ResumeCsv = & docker exec -e "MYSQL_PWD=$DbPassword" $ContainerName mysql "-u$DbUser" --batch --raw $DbName -e "$ResumeQuery"
$ResumeCsv | Out-File -FilePath $ResumeManifestFilePath -Encoding utf8
Write-Host "  -> Resume storage references saved: $ResumeManifestFilePath" -ForegroundColor Green

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " Backup complete! Ready for restore rehearsal." -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
