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
    - Runs in non-web CLI mode (web-application-type=none) and exits cleanly without hanging.

.PARAMETER Email
    Target TPO account email (e.g., tpo@college.edu). If omitted, the script prompts for it.

.PARAMETER Profile
    Spring active profile(s) (default: "prod,update-tpo-password"). Use "local,update-tpo-password" for local testing.

.EXAMPLE
    .\scripts\update-tpo-password.ps1
    # Prompts for target email and securely prompts for password via Read-Host -AsSecureString.

.EXAMPLE
    .\scripts\update-tpo-password.ps1 -Email "tpo@college.edu" -Profile "local,update-tpo-password"
#>

[CmdletBinding()]
param(
    [string]$Email = "",
    [string]$Profile = "prod,update-tpo-password"
)

$ErrorActionPreference = "Stop"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " PlacementDesk — Secure TPO Password Manager" -ForegroundColor Cyan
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

# 2. Prompt for Password via SecureString (Prevents process command-line argument leakage)
$SecurePassword = Read-Host -AsSecureString "Enter New TPO Password (minimum 12 characters)"
$BSTR = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($SecurePassword)
$PlainPassword = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($BSTR)

# Immediately free unmanaged BSTR memory
[System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($BSTR)

if ($null -eq $PlainPassword -or $PlainPassword.Length -lt 12) {
    $PlainPassword = $null
    Write-Error "Password must contain at least 12 characters. Aborting update."
    exit 1
}

Write-Host "Applying credential update for existing approved TPO: $NormalizedEmail" -ForegroundColor Yellow
Write-Host "Spring Profiles: $Profile" -ForegroundColor Gray

# 3. Execute Spring Boot Runner with Scoped Environment Variables & WebApplicationType.NONE
$PrevUpdateEmail = $env:PLACEMENTDESK_UPDATE_TPO_EMAIL
$PrevUpdatePassword = $env:PLACEMENTDESK_UPDATE_TPO_PASSWORD
$PrevBootstrapEmail = $env:PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL
$PrevBootstrapPassword = $env:PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD

try {
    $env:PLACEMENTDESK_UPDATE_TPO_EMAIL = $NormalizedEmail
    $env:PLACEMENTDESK_UPDATE_TPO_PASSWORD = $PlainPassword

    # Remove managed variable reference immediately
    $PlainPassword = $null

    $ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
    $ProjectRoot = Resolve-Path (Join-Path $ScriptDir "..")
    $BackendDir = Join-Path $ProjectRoot "backend"
    $JarPath = Join-Path $BackendDir "target\placementdesk-backend-0.0.1-SNAPSHOT.jar"

    if (Test-Path $JarPath) {
        Write-Host "Executing packaged jar in CLI mode (web-application-type=none)..." -ForegroundColor Green
        & java "-Dspring.profiles.active=$Profile" "-Dspring.main.web-application-type=none" -jar $JarPath --spring.main.web-application-type=none
    } else {
        Write-Host "Executing via Maven wrapper in CLI mode (web-application-type=none)..." -ForegroundColor Green
        Push-Location $BackendDir
        try {
            & .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=$Profile" "-Dspring-boot.run.arguments=--spring.main.web-application-type=none"
        } finally {
            Pop-Location
        }
    }

    if ($LASTEXITCODE -eq 0) {
        Write-Host "TPO password update and session revocation completed successfully." -ForegroundColor Green
    } else {
        Write-Error "TPO password update process exited with code $LASTEXITCODE."
    }
} finally {
    # 4. Wipe temporary credentials from environment and restore previous state
    if ($null -ne $PrevUpdateEmail) {
        $env:PLACEMENTDESK_UPDATE_TPO_EMAIL = $PrevUpdateEmail
    } else {
        Remove-Item Env:\PLACEMENTDESK_UPDATE_TPO_EMAIL -ErrorAction SilentlyContinue
    }

    if ($null -ne $PrevUpdatePassword) {
        $env:PLACEMENTDESK_UPDATE_TPO_PASSWORD = $PrevUpdatePassword
    } else {
        Remove-Item Env:\PLACEMENTDESK_UPDATE_TPO_PASSWORD -ErrorAction SilentlyContinue
    }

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
