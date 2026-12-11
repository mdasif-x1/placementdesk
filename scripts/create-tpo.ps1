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
Write-Host " PlacementDesk - Secure TPO Account Bootstrap Utility" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

$JarVerifierScript = Join-Path $PSScriptRoot "Test-ExecutableJar.ps1"
if (-not (Test-Path -LiteralPath $JarVerifierScript)) {
    Write-Error "Required verifier script not found at '$JarVerifierScript'."
    exit 1
}
. $JarVerifierScript

$SecurePassword = $null
$ConfirmPassword = $null
$PlainPassword = $null
$PlainConfirm = $null

try {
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
        Write-Error "Password must contain at least 12 characters. Aborting bootstrap."
        exit 1
    }

    $ConfirmPassword = Read-Host -AsSecureString "Confirm TPO Password"
    $BSTR2 = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($ConfirmPassword)
    $PlainConfirm = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($BSTR2)
    [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($BSTR2)

    if ($PlainPassword -ne $PlainConfirm) {
        Write-Error "Passwords do not match. Aborting bootstrap."
        exit 1
    }
    $PlainConfirm = $null

    # Dispose SecureString instances immediately after successful confirmation
    if ($null -ne $SecurePassword) {
        $SecurePassword.Dispose()
        $SecurePassword = $null
    }
    if ($null -ne $ConfirmPassword) {
        $ConfirmPassword.Dispose()
        $ConfirmPassword = $null
    }

    # 3. Environment Verification & Safeguards
    $SpringProfiles = if ($Environment -eq "prod") { "prod,bootstrap-tpo" } else { "local,bootstrap-tpo" }

    if ($Environment -eq "prod") {
        Write-Host "WARNING: You are about to run TPO bootstrap against the PRODUCTION environment!" -ForegroundColor Red
        Write-Host "Target Profile: $SpringProfiles" -ForegroundColor Yellow

        # Verify that datasource variables are present in shell when running in prod mode to prevent silent localhost fallback
        if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_URL) -and [string]::IsNullOrWhiteSpace($env:PLACEMENTDESK_DB_URL)) {
            Write-Error "SPRING_DATASOURCE_URL is not set in this session. Running with -Environment prod requires production database connection variables to prevent accidental fallback to localhost. Aborting."
            exit 1
        }
        if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_USERNAME) -and [string]::IsNullOrWhiteSpace($env:PLACEMENTDESK_DB_USERNAME)) {
            Write-Error "SPRING_DATASOURCE_USERNAME is not set in this session. Aborting production bootstrap."
            exit 1
        }
        if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_PASSWORD) -and [string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
            Write-Error "SPRING_DATASOURCE_PASSWORD is not set in this session. Aborting production bootstrap."
            exit 1
        }

        # Prevent accidental localhost targeting in prod mode and enforce MySQL JDBC scheme
        $EffectiveUrl = if (-not [string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_URL)) { $env:SPRING_DATASOURCE_URL } else { $env:PLACEMENTDESK_DB_URL }
        if ($EffectiveUrl -match 'localhost|127\.0\.0\.1') {
            Write-Error "Database URL points to localhost/127.0.0.1 but -Environment prod was specified. Aborting to prevent accidental local execution in prod mode."
            exit 1
        }
        if ($EffectiveUrl -notmatch '^jdbc:mysql:') {
            Write-Error "Database URL does not use the required MySQL JDBC scheme ('jdbc:mysql:'). Aborting."
            exit 1
        }

        $ConfirmProd = Read-Host "Are you sure you want to proceed with PRODUCTION bootstrap? (type 'yes' to confirm)"
        if ($ConfirmProd.Trim().ToLowerInvariant() -ne "yes") {
            Write-Host "Production execution cancelled by operator." -ForegroundColor Yellow
            exit 0
        }
    } else {
        Write-Host "Target Environment: LOCAL ($SpringProfiles)" -ForegroundColor Green
    }

    Write-Host "Initiating TPO bootstrap for: $NormalizedEmail" -ForegroundColor Yellow

    # 4. Scope Execution Environment Variables & WebApplicationType.NONE
    $env:PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL = $NormalizedEmail
    $env:PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD = $PlainPassword

    # Release plaintext password reference immediately after assignment to execution scope
    $PlainPassword = $null

    $ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
    $BackendDir = Join-Path $ProjectRoot "backend"
    $JarPath = Join-Path $BackendDir "target\placementdesk-backend-0.0.1-SNAPSHOT.jar"
    $MvnwCmd = Join-Path $BackendDir "mvnw.cmd"

    # Step 4a: Eliminate stale artifact reuse and check for process file locks
    if (Test-Path -LiteralPath $JarPath) {
        try {
            Remove-Item -LiteralPath $JarPath -Force -ErrorAction Stop
        } catch {
            Write-Error "Cannot remove existing artifact '$JarPath'. A running process (such as a local Spring Boot backend dev server) is actively locking the JAR file. Stop the running backend process and rerun this script. Stale or locked artifacts will never be executed."
            exit 1
        }
    }

    # Step 4b: Mandatory Maven wrapper enforcement
    if (-not (Test-Path -LiteralPath $MvnwCmd)) {
        Write-Error "Required Maven wrapper not found at '$MvnwCmd'. Operational builds strictly require the repository Maven wrapper (backend/mvnw.cmd) and will not fall back to system Maven. Aborting."
        exit 1
    }

    $BuildStartTime = (Get-Date).ToUniversalTime()

    # Step 4c: Mandatory fresh build from current repository sources using repository wrapper
    Write-Host "Building fresh executable Spring Boot artifact from source (mvnw.cmd clean package -DskipTests)..." -ForegroundColor Yellow
    Push-Location $BackendDir
    try {
        & .\mvnw.cmd clean package -DskipTests
        $MvnExitCode = $LASTEXITCODE
    } finally {
        Pop-Location
    }

    if ($MvnExitCode -ne 0) {
        Write-Error "Maven clean package failed with exit code $MvnExitCode. Aborting bootstrap. Stale artifacts will not be executed."
        exit $MvnExitCode
    }

    # Step 4d: Rigorous verification of the newly built artifact
    if (-not (Test-Path -LiteralPath $JarPath)) {
        Write-Error "Build finished with exit code 0 but target artifact was not found at '$JarPath'."
        exit 1
    }

    $JarItem = Get-Item -LiteralPath $JarPath
    if ($JarItem.LastWriteTimeUtc -lt $BuildStartTime.AddSeconds(-5)) {
        Write-Error "Target artifact timestamp ($($JarItem.LastWriteTimeUtc.ToString('o'))) predates build start time ($($BuildStartTime.ToString('o'))). Refusing to execute potentially stale artifact."
        exit 1
    }

    if (-not (Test-ExecutableSpringBootJar -Path $JarPath)) {
        Write-Error "Newly built JAR failed validation. It is not a valid executable Spring Boot fat JAR with launcher and dependencies. Aborting."
        exit 1
    }

    Write-Host "Verified fresh executable Spring Boot JAR: $JarPath ($($JarItem.Length) bytes)" -ForegroundColor Green
    Write-Host "Executing packaged jar in CLI mode (web-application-type=none)..." -ForegroundColor Green
    & java "-Dspring.profiles.active=$SpringProfiles" "-Dspring.main.web-application-type=none" -jar $JarPath --spring.main.web-application-type=none

    if ($LASTEXITCODE -eq 0) {
        Write-Host "TPO bootstrap completed successfully for $NormalizedEmail." -ForegroundColor Green
    } else {
        Write-Error "TPO bootstrap process exited with code $LASTEXITCODE."
        exit $LASTEXITCODE
    }
} finally {
    # 5. Unconditionally clear temporary bootstrap credentials from environment without affecting unrelated variables
    Remove-Item Env:\PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL -ErrorAction SilentlyContinue
    Remove-Item Env:\PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD -ErrorAction SilentlyContinue

    $PlainPassword = $null
    $PlainConfirm = $null
    if ($null -ne $SecurePassword) {
        try { $SecurePassword.Dispose() } catch {}
        $SecurePassword = $null
    }
    if ($null -ne $ConfirmPassword) {
        try { $ConfirmPassword.Dispose() } catch {}
        $ConfirmPassword = $null
    }
    Write-Host "Environment scrubbed. Operator credentials cleared." -ForegroundColor Gray
}
