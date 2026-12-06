param([string]$JavaExe = 'java')
$ErrorActionPreference = 'Stop'
Push-Location -LiteralPath $PSScriptRoot
$project = 'simulator-verify-' + [Guid]::NewGuid().ToString('N').Substring(0, 10)
$variables = 'SIM_DB_URL','SIM_DB_USER','SIM_DB_PASSWORD','SIM_DB_ADMIN_PASSWORD','SIM_DB_PORT'
$saved = @{}
foreach ($name in $variables) { $saved[$name] = [Environment]::GetEnvironmentVariable($name) }
try {
    $env:SIM_DB_ADMIN_PASSWORD = [Guid]::NewGuid().ToString('N')
    $env:SIM_DB_PASSWORD = [Guid]::NewGuid().ToString('N')
    $env:SIM_DB_USER = 'simulator_app'
    $env:SIM_DB_PORT = '0'
    function Start-Database {
        docker compose -p $project up -d --wait --wait-timeout 60 db
        if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL test service did not start.' }
        $endpoint = docker compose -p $project port db 5432
        if ($LASTEXITCODE -ne 0 -or $endpoint -notmatch '^127\.0\.0\.1:(\d+)$') {
            throw 'Test port is not published on loopback.'
        }
        $env:SIM_DB_URL = "jdbc:postgresql://$endpoint/simulator"
    }

    Start-Database
    docker compose -p $project exec -T db postgres --version
    if ($LASTEXITCODE -ne 0) { throw 'Could not read the PostgreSQL server version.' }
    & $JavaExe '-Djava.awt.headless=true' -cp 'simulator.jar;checks' sim.PostgresChecks initial pg-screen.png
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL integration checks failed.' }
    docker compose -p $project down
    if ($LASTEXITCODE -ne 0) { throw 'Could not recreate the test service.' }
    Start-Database
    & $JavaExe '-Djava.awt.headless=true' -cp 'simulator.jar;checks' sim.PostgresChecks after-restart
    if ($LASTEXITCODE -ne 0) { throw 'Could not confirm persistent records.' }
    Write-Output 'PASS: 9 PostgreSQL integration checks'
} finally {
    # This project has a unique name and its database contains only the test records.
    docker compose -p $project down --volumes
    foreach ($name in $variables) {
        [Environment]::SetEnvironmentVariable($name, $saved[$name])
    }
    Pop-Location
}