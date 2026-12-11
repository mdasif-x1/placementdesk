<#
.SYNOPSIS
    Secure operator-controlled TPO password updater for PlacementDesk.

.DESCRIPTION
    Safely updates an existing APPROVED TPO account's password using the application's
    configured BCrypt password encoder and revokes all active Spring Session JDBC sessions.

    Guarantees:
    - Never creates a new TPO or student account.
    - Never modifies accounts belonging to non-TPO roles or unapproved states.
    - Never exposes passwords in process history (Get-Process / command-line arguments) or logs.
    - Prompts for password securely via Read-Host -AsSecureString with confirmation.
    - Runs in non-web CLI mode (web-application-type=none) and exits cleanly without hanging.
    - Scopes credentials and wipes them from environment in a finally block.

.PARAMETER Email
    Target TPO account email (e.g., tpo@college.edu). If omitted, the script prompts for it.

.PARAMETER Environment
    Target deployment environment: 'local' or 'prod' (default: 'prod').

.PARAMETER Profile
    Spring active profile(s) (default: derived from -Environment, e.g., "prod,update-tpo-password" or "local,update-tpo-password").

.EXAMPLE
    .\scripts\update-tpo-password.ps1
    # Prompts for target email and securely prompts for password with confirmation via Read-Host -AsSecureString.

.EXAMPLE
    .\scripts\update-tpo-password.ps1 -Email "tpo@college.edu" -Environment local

.EXAMPLE
    .\scripts\update-tpo-password.ps1 -Email "tpo@college.edu" -Profile "local,update-tpo-password"
#>

[CmdletBinding()]
param(
    [string]$Email = "",
    [ValidateSet("local", "prod", "")]
    [string]$Environment = "",
    [string]$Profile = ""
)

$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($Profile)) {
    if ($Environment -eq "local") {
        $Profile = "local,update-tpo-password"
    } else {
        $Profile = "prod,update-tpo-password"
    }
}

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " PlacementDesk - Secure TPO Password Manager" -ForegroundColor Cyan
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

    # Safeguard check for production environment variables
    if ($Profile -like "*prod*") {
        if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_URL) -and [string]::IsNullOrWhiteSpace($env:PLACEMENTDESK_DB_URL)) {
            Write-Error "SPRING_DATASOURCE_URL is not set in this session. Running with production profile requires production database connection variables to prevent accidental fallback to localhost. Aborting."
            exit 1
        }
        if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_USERNAME) -and [string]::IsNullOrWhiteSpace($env:PLACEMENTDESK_DB_USERNAME)) {
            Write-Error "SPRING_DATASOURCE_USERNAME is not set in this session. Aborting production password update."
            exit 1
        }
        if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_PASSWORD) -and [string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
            Write-Error "SPRING_DATASOURCE_PASSWORD is not set in this session. Aborting production password update."
            exit 1
        }

        # Prevent accidental localhost targeting in prod mode and enforce MySQL JDBC scheme
        $EffectiveUrl = if (-not [string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_URL)) { $env:SPRING_DATASOURCE_URL } else { $env:PLACEMENTDESK_DB_URL }
        if ($EffectiveUrl -match 'localhost|127\.0\.0\.1') {
            Write-Error "Database URL points to localhost/127.0.0.1 but production profile was specified. Aborting to prevent accidental local execution in prod mode."
            exit 1
        }
        if ($EffectiveUrl -notmatch '^jdbc:mysql:') {
            Write-Error "Database URL does not use the required MySQL JDBC scheme ('jdbc:mysql:'). Aborting."
            exit 1
        }
    }

    # 2. Prompt for Password via SecureString (Prevents process command-line argument leakage)
    $SecurePassword = Read-Host -AsSecureString "Enter New TPO Password (minimum 12 characters)"
    $BSTR1 = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($SecurePassword)
    $PlainPassword = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($BSTR1)
    [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($BSTR1)

    if ($null -eq $PlainPassword -or $PlainPassword.Length -lt 12) {
        Write-Error "Password must contain at least 12 characters. Aborting update."
        exit 1
    }

    $ConfirmPassword = Read-Host -AsSecureString "Confirm New TPO Password"
    $BSTR2 = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($ConfirmPassword)
    $PlainConfirm = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($BSTR2)
    [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($BSTR2)

    if ($PlainPassword -ne $PlainConfirm) {
        Write-Error "Passwords do not match. Aborting update."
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

    Write-Host "Applying credential update for existing approved TPO: $NormalizedEmail" -ForegroundColor Yellow
    Write-Host "Spring Profiles: $Profile" -ForegroundColor Gray

    # 3. Scope Execution Environment Variables & WebApplicationType.NONE
    $env:PLACEMENTDESK_UPDATE_TPO_EMAIL = $NormalizedEmail
    $env:PLACEMENTDESK_UPDATE_TPO_PASSWORD = $PlainPassword

    # Release plaintext password reference immediately after assignment to execution scope
    $PlainPassword = $null

    $ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
    $BackendDir = Join-Path $ProjectRoot "backend"
    $JarPath = Join-Path $BackendDir "target\placementdesk-backend-0.0.1-SNAPSHOT.jar"
    $MvnwCmd = Join-Path $BackendDir "mvnw.cmd"

    # Step 3a: Eliminate stale artifact reuse and check for process file locks
    if (Test-Path -LiteralPath $JarPath) {
        try {
            Remove-Item -LiteralPath $JarPath -Force -ErrorAction Stop
        } catch {
            Write-Error "Cannot remove existing artifact '$JarPath'. A running process (such as a local Spring Boot backend dev server) is actively locking the JAR file. Stop the running backend process and rerun this script. Stale or locked artifacts will never be executed."
            exit 1
        }
    }

    # Step 3b: Mandatory Maven wrapper enforcement
    if (-not (Test-Path -LiteralPath $MvnwCmd)) {
        Write-Error "Required Maven wrapper not found at '$MvnwCmd'. Operational builds strictly require the repository Maven wrapper (backend/mvnw.cmd) and will not fall back to system Maven. Aborting."
        exit 1
    }

    $BuildStartTime = (Get-Date).ToUniversalTime()

    # Step 3c: Mandatory fresh build from current repository sources using repository wrapper
    Write-Host "Building fresh executable Spring Boot artifact from source (mvnw.cmd clean package -DskipTests)..." -ForegroundColor Yellow
    Push-Location $BackendDir
    try {
        & .\mvnw.cmd clean package -DskipTests
        $MvnExitCode = $LASTEXITCODE
    } finally {
        Pop-Location
    }

    if ($MvnExitCode -ne 0) {
        Write-Error "Maven clean package failed with exit code $MvnExitCode. Aborting update. Stale artifacts will not be executed."
        exit $MvnExitCode
    }

    # Step 3d: Rigorous verification of the newly built artifact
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
    & java "-Dspring.profiles.active=$Profile" "-Dspring.main.web-application-type=none" -jar $JarPath --spring.main.web-application-type=none

    if ($LASTEXITCODE -eq 0) {
        Write-Host "TPO password update and session revocation completed successfully." -ForegroundColor Green
    } else {
        Write-Error "TPO password update process exited with code $LASTEXITCODE."
        exit $LASTEXITCODE
    }
} finally {
    # 4. Unconditionally clear temporary update credentials from environment without affecting unrelated variables
    Remove-Item Env:\PLACEMENTDESK_UPDATE_TPO_EMAIL -ErrorAction SilentlyContinue
    Remove-Item Env:\PLACEMENTDESK_UPDATE_TPO_PASSWORD -ErrorAction SilentlyContinue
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
