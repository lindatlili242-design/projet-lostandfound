param([string]$Maven)

$ErrorActionPreference = 'Stop'
$project = $PSScriptRoot
if (!$Maven) {
    $installed = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($installed) {
        $Maven = $installed.Source
    } else {
        $idea = Join-Path $env:LOCALAPPDATA 'Programs'
        $Maven = Get-ChildItem -Path $idea -Directory -Filter 'IntelliJ IDEA*' |
            ForEach-Object { Join-Path $_.FullName 'plugins/maven-plugin/lib/maven3/bin/mvn.cmd' } |
            Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
    }
}
if (!$Maven) { throw 'Maven est introuvable. Indique le chemin vers mvn.cmd avec -Maven.' }

Push-Location -LiteralPath $project
try {
    & $Maven -q compile javafx:run
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
