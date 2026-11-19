# ---------------------------------------------------------------------------
# start-azure.ps1 - starts the Spring Boot backend using backend\.env
#
# Spring Boot does not read .env files by itself, so this script loads the
# KEY=VALUE lines from backend\.env into process environment variables and
# then runs mvnw.cmd spring-boot:run.
#
# Usage:  powershell -ExecutionPolicy Bypass -File .\start-azure.ps1
# ---------------------------------------------------------------------------

$ErrorActionPreference = "Stop"
$envFile = Join-Path $PSScriptRoot ".env"

if (-not (Test-Path $envFile)) {
    Write-Error "Missing $envFile - create it with DB_URL, DB_USERNAME and DB_PASSWORD."
    exit 1
}

Get-Content $envFile | ForEach-Object {
    $line = $_.Trim()
    if (-not $line -or $line.StartsWith("#")) { return }
    $idx = $line.IndexOf("=")
    if ($idx -lt 1) { return }
    $key = $line.Substring(0, $idx).Trim()
    $value = $line.Substring($idx + 1).Trim()
    if ($value.Length -ge 2 -and $value.StartsWith('"') -and $value.EndsWith('"')) {
        $value = $value.Substring(1, $value.Length - 2)
    }
    Set-Item -Path "env:$key" -Value $value
}

Write-Host "DB_URL      = $env:DB_URL"
Write-Host "DB_USERNAME = $env:DB_USERNAME"
Write-Host "DB_PASSWORD = $($env:DB_PASSWORD -replace '.', '*')"
Write-Host "Starting the backend..."
Write-Host ""

Set-Location $PSScriptRoot
& .\mvnw.cmd spring-boot:run
