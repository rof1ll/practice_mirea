param([string]$JdkHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
function Tool($name) {
    if ($JdkHome) { return Join-Path $JdkHome "bin/$name.exe" }
    return $name
}
New-Item -ItemType Directory -Force -Path 'out','checks' | Out-Null
$mainFiles = @(Get-ChildItem -LiteralPath 'src/sim' -Filter '*.java' | ForEach-Object {"src/sim/$($_.Name)"})
$testFiles = @(Get-ChildItem -LiteralPath 'test/sim' -Filter '*.java' | ForEach-Object {"test/sim/$($_.Name)"})
& (Tool javac) -encoding UTF-8 --release 21 -d out @mainFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Tool javac) -encoding UTF-8 --release 21 -cp out -d checks @testFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Tool jar) --create --file simulator.jar --manifest manifest.mf -C out .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Tool java) '-Djava.awt.headless=true' -cp 'out;checks;lib/*' sim.Checks 'screen.png'
exit $LASTEXITCODE