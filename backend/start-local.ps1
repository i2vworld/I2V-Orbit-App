# GroundOps local/offline backend startup.
# Loads only .env.local so the Azure .env is never used for local development.
$ErrorActionPreference = "Stop"
$envFile = Join-Path $PSScriptRoot ".env.local"
if (-not (Test-Path -LiteralPath $envFile)) {
    throw "Missing $envFile. Create the local environment file before starting the local backend."
}

# Do not inherit any Azure or foreign database configuration.
foreach ($name in @(
    "DB_URL", "DB_USERNAME", "DB_PASSWORD", "DB_HOST", "DB_PORT", "DB_NAME",
    "SPRING_PROFILES_ACTIVE", "SPRING_DATASOURCE_URL", "SPRING_DATASOURCE_USERNAME",
    "SPRING_DATASOURCE_PASSWORD", "AUTH_JWT_SECRET", "FLYWAY_ENABLED")) {
    Remove-Item -Path "env:$name" -ErrorAction SilentlyContinue
}

Get-Content -LiteralPath $envFile | ForEach-Object {
    $line = $_.Trim()
    if (-not $line -or $line.StartsWith("#")) { return }
    $index = $line.IndexOf("=")
    if ($index -lt 1) { return }
    $key = $line.Substring(0, $index).Trim()
    $value = $line.Substring($index + 1).Trim()
    if ($value.Length -ge 2 -and $value.StartsWith('"') -and $value.EndsWith('"')) {
        $value = $value.Substring(1, $value.Length - 2)
    }
    Set-Item -Path "env:$key" -Value $value
}

# The local profile is mandatory; never fall back to Azure.
$env:SPRING_PROFILES_ACTIVE = "local"
if ($env:DB_URL -notmatch "AttendanceManagementDB") {
    throw "Local DB_URL must target AttendanceManagementDB."
}

$jdk = "C:\Java\jdk-25.0.1"
if (-not (Test-Path -LiteralPath (Join-Path $jdk "bin\java.exe"))) {
    throw "JDK 25 not found at $jdk. Install the local Java 25 JDK first."
}
$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$env:Path"

Write-Host "GroundOps local profile"
Write-Host "SPRING_PROFILES_ACTIVE=$env:SPRING_PROFILES_ACTIVE"
Write-Host "DB_URL=$env:DB_URL"
Write-Host "FLYWAY_ENABLED=$env:FLYWAY_ENABLED"
Write-Host "JAVA_HOME=$env:JAVA_HOME"
Write-Host ""

Set-Location -LiteralPath $PSScriptRoot
& .\mvnw.cmd spring-boot:run
