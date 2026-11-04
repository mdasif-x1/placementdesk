<#
.SYNOPSIS
    Secure operator-controlled TPO account creation and bootstrap for PlacementDesk.

.DESCRIPTION
    Safely bootstraps or updates a dedicated TPO account using the application's
    built-in TpoBootstrapRunner under the 'bootstrap-tpo' Spring profile.

    Guarantees:
    - Never exposes passwords in process history (Get-Process / command-line arguments) or logs.
    - Prompts for password securely via Read-Host -AsSecureString with confirmation.
    - Validates minimum 12-character password length and valid email format before launching.
    - Supports explicit target environments: 'local' and 'prod' (defaults to 'local').
    - Never silently falls back from production to local database.
    - Protects existing Student accounts from collision (aborts if email belongs to a student).
    - Idempotently updates existing approved TPO accounts and revokes active sessions.
    - Runs in non-web CLI mode (web-application-type=none) and terminates cleanly.
    - Scopes credentials and wipes them from environment in a finally block.

.PARAMETER Email
    Target TPO account email (e.g., tpo.admin@college.edu). If omitted, the script prompts for it.

.PARAMETER Environment
    Target deployment environment: 'local' (default) or 'prod'.

.EXAMPLE
    .\scripts\create-tpo.ps1 -Email "tpo.admin@college.edu" -Environment local

.EXAMPLE
    .\scripts\create-tpo.ps1 -Email "tpo.admin@college.edu" -Environment prod
#>

[CmdletBinding()]
param(
    [string]$Email = "",
    [ValidateSet("local", "prod")]
    [string]$Environment = "local"
)

$ErrorActionPreference = "Stop"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " PlacementDesk — Secure TPO Account Bootstrap Utility" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Resolve Target Email
if ([string]::IsNullOrWhiteSpace($Email)) {
    $Email = Read-Host "Enter Target TPO Email Address"
}

$NormalizedEmail = $Email.Trim().ToLowerInvariant()
if ($NormalizedEmail -notmatch '^[^@\s]+@[^@\s]+\.[^@\s]+$') {
    Write-Error "Invalid email format: '$NormalizedEmail'"
    exit 1
}

# 2. Prompt for Password via SecureString
$SecurePassword = Read-Host -AsSecureString "Enter TPO Password (minimum 12 characters)"
$BSTR1 = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($SecurePassword)
$PlainPassword = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($BSTR1)
[System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($BSTR1)

if ($null -eq $PlainPassword -or $PlainPassword.Length -lt 12) {
    $PlainPassword = $null
    Write-Error "Password must contain at least 12 characters. Aborting bootstrap."
    exit 1
}

$ConfirmPassword = Read-Host -AsSecureString "Confirm TPO Password"
$BSTR2 = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($ConfirmPassword)
$PlainConfirm = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($BSTR2)
[System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($BSTR2)

if ($PlainPassword -ne $PlainConfirm) {
    $PlainPassword = $null
    $PlainConfirm = $null
    Write-Error "Passwords do not match. Aborting bootstrap."
    exit 1
}
$PlainConfirm = $null

# 3. Environment Verification & Safeguards
$SpringProfiles = if ($Environment -eq "prod") { "prod,bootstrap-tpo" } else { "local,bootstrap-tpo" }

if ($Environment -eq "prod") {
    Write-Host "WARNING: You are about to run TPO bootstrap against the PRODUCTION environment!" -ForegroundColor Red
    Write-Host "Target Profile: $SpringProfiles" -ForegroundColor Yellow

    # Verify that datasource variables are present in shell when running in prod mode to prevent silent localhost fallback
    if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_URL) -and [string]::IsNullOrWhiteSpace($env:PLACEMENTDESK_DB_URL)) {
        $PlainPassword = $null
        Write-Error "SPRING_DATASOURCE_URL is not set in this session. Running with -Environment prod requires production database connection variables to prevent accidental fallback to localhost. Aborting."
        exit 1
    }
    if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_USERNAME) -and [string]::IsNullOrWhiteSpace($env:PLACEMENTDESK_DB_USERNAME)) {
        $PlainPassword = $null
        Write-Error "SPRING_DATASOURCE_USERNAME is not set in this session. Aborting production bootstrap."
        exit 1
    }
    if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_PASSWORD) -and [string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
        $PlainPassword = $null
        Write-Error "SPRING_DATASOURCE_PASSWORD is not set in this session. Aborting production bootstrap."
        exit 1
    }

    $ConfirmProd = Read-Host "Are you sure you want to proceed with PRODUCTION bootstrap? (type 'yes' to confirm)"
    if ($ConfirmProd.Trim().ToLowerInvariant() -ne "yes") {
        $PlainPassword = $null
        Write-Host "Production execution cancelled by operator." -ForegroundColor Yellow
        exit 0
    }
} else {
    Write-Host "Target Environment: LOCAL ($SpringProfiles)" -ForegroundColor Green
}

Write-Host "Initiating TPO bootstrap for: $NormalizedEmail" -ForegroundColor Yellow

# 4. Execute Spring Boot Runner with Scoped Environment Variables & WebApplicationType.NONE
$PrevBootstrapEmail = $env:PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL
$PrevBootstrapPassword = $env:PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD

try {
    $env:PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL = $NormalizedEmail
    $env:PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD = $PlainPassword

    # Remove managed variable reference immediately
    $PlainPassword = $null

    $ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
    $ProjectRoot = Resolve-Path (Join-Path $ScriptDir "..")
    $BackendDir = Join-Path $ProjectRoot "backend"
    $JarPath = Join-Path $BackendDir "target\placementdesk-backend-0.0.1-SNAPSHOT.jar"

    if (Test-Path $JarPath) {
        Write-Host "Executing packaged jar in CLI mode (web-application-type=none)..." -ForegroundColor Green
        & java "-Dspring.profiles.active=$SpringProfiles" "-Dspring.main.web-application-type=none" -jar $JarPath --spring.main.web-application-type=none
    } else {
        Write-Host "Executing via Maven wrapper in CLI mode (web-application-type=none)..." -ForegroundColor Green
        Push-Location $BackendDir
        try {
            & .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=$SpringProfiles" "-Dspring-boot.run.arguments=--spring.main.web-application-type=none"
        } finally {
            Pop-Location
        }
    }

    if ($LASTEXITCODE -eq 0) {
        Write-Host "TPO bootstrap completed successfully for $NormalizedEmail." -ForegroundColor Green
    } else {
        Write-Error "TPO bootstrap process exited with code $LASTEXITCODE."
        exit $LASTEXITCODE
    }
} finally {
    # 5. Wipe temporary credentials from environment and restore previous state
    if ($null -ne $PrevBootstrapEmail) {
        $env:PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL = $PrevBootstrapEmail
    } else {
        Remove-Item Env:\PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL -ErrorAction SilentlyContinue
    }

    if ($null -ne $PrevBootstrapPassword) {
        $env:PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD = $PrevBootstrapPassword
    } else {
        Remove-Item Env:\PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD -ErrorAction SilentlyContinue
    }
    Write-Host "Environment scrubbed. Operator credentials cleared." -ForegroundColor Gray
}
