param(
    [string]$BindAddress = "0.0.0.0"
)

$ErrorActionPreference = "Stop"

$projectRoot = Split-Path $PSScriptRoot -Parent
$webRoot = Join-Path $projectRoot "game-web"
if (-not (Get-Command npm.cmd -ErrorAction SilentlyContinue)) {
    # A window opened before Node.js was installed still has the old PATH.
    $env:Path = @(
        $env:Path
        [Environment]::GetEnvironmentVariable("Path", "Machine")
        [Environment]::GetEnvironmentVariable("Path", "User")
        (Join-Path $env:ProgramFiles "nodejs")
    ) -join ";"
    if (-not (Get-Command npm.cmd -ErrorAction SilentlyContinue)) {
        Write-Host "npm was not found. Install Node.js 22.18 or newer from https://nodejs.org/, then open a new PowerShell window."
        exit 1
    }
}

Push-Location $webRoot
try {
    # npm.cmd, not npm: some versions of npm.ps1 drop a letter and run "pm", and npm.ps1 can be blocked by policy.
    & npm.cmd ci
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }

    & npm.cmd run dev -- --host $BindAddress
    exit $LASTEXITCODE
}
finally {
    Pop-Location
}
