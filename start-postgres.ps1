param(
    [ValidateRange(1, 65535)][int]$DatabasePort = 55432,
    [string]$JavaExe = 'java'
)
$ErrorActionPreference = 'Stop'
Push-Location -LiteralPath $PSScriptRoot
$settings = @{}
$envNames = 'SIM_DB_URL','SIM_DB_USER','SIM_DB_PASSWORD','SIM_DB_ADMIN_PASSWORD','SIM_DB_PORT'
foreach ($name in $envNames) { $settings[$name] = [Environment]::GetEnvironmentVariable($name) }
try {
    if (-not (Test-Path -LiteralPath '.env')) {
        $generator = [Security.Cryptography.RandomNumberGenerator]::Create()
        try {
            $lines = foreach ($name in 'SIM_DB_ADMIN_PASSWORD','SIM_DB_PASSWORD') {
                $bytes = New-Object byte[] 24
                $generator.GetBytes($bytes)
                $hex = [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
                "$name=$hex"
            }
        } finally {
            $generator.Dispose()
        }
        $file = [IO.File]::Open((Join-Path $PSScriptRoot '.env'), [IO.FileMode]::CreateNew)
        try {
            $writer = [IO.StreamWriter]::new($file)
            try { $writer.WriteLine(($lines -join [Environment]::NewLine)) }
            finally { $writer.Dispose() }
        } finally {
            $file.Dispose()
        }
    }

    $dotenv = Get-Content -LiteralPath '.env' -Raw | ConvertFrom-StringData
    foreach ($name in 'SIM_DB_ADMIN_PASSWORD','SIM_DB_PASSWORD') {
        if ([string]::IsNullOrWhiteSpace($dotenv[$name])) {
            throw "Specify $name in .env."
        }
        [Environment]::SetEnvironmentVariable($name, $dotenv[$name])
    }
    $env:SIM_DB_PORT = [string]$DatabasePort
    $env:SIM_DB_URL = "jdbc:postgresql://127.0.0.1:$DatabasePort/simulator"
    $env:SIM_DB_USER = 'simulator_app'

    docker compose up -d --wait --wait-timeout 60 db
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL did not start.' }
    & $JavaExe -jar simulator.jar
    if ($LASTEXITCODE -ne 0) { throw 'Java application did not start.' }
} finally {
    foreach ($name in $envNames) {
        [Environment]::SetEnvironmentVariable($name, $settings[$name])
    }
    Pop-Location
}