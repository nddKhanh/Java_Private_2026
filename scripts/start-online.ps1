$ErrorActionPreference = "Stop"

# Runs the game for the Internet: the server serves the built page, /api and /game on 127.0.0.1:8080.
$projectRoot = Split-Path $PSScriptRoot -Parent
$settings = Join-Path $projectRoot ".env.online"
$tunnelToken = ""
$enabled = $false
if (Test-Path -LiteralPath $settings) {
    foreach ($line in Get-Content -LiteralPath $settings) {
        if ($line -match '^\s*ONLINE_ENABLED\s*=\s*true\s*$') {
            $enabled = $true
        }
        if ($line -match '^\s*CLOUDFLARE_TUNNEL_TOKEN\s*=\s*(.*?)\s*$') {
            $tunnelToken = $Matches[1]
        }
    }
}
if (-not $enabled) {
    Write-Host "Online mode is off. Set ONLINE_ENABLED=true in .env.online to turn it on."
    exit 1
}
if ($tunnelToken -and -not (Get-Command cloudflared -ErrorAction SilentlyContinue)) {
    throw "cloudflared was not found. Install it or leave CLOUDFLARE_TUNNEL_TOKEN empty."
}

$previousProfile = $env:SPRING_PROFILES_ACTIVE
$previousAddress = $env:GAME_SERVER_ADDRESS
$previousPort = $env:GAME_SERVER_PORT
$tunnel = $null
Push-Location (Join-Path $projectRoot "game-web")
try {
    & npm.cmd ci
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    & npm.cmd run build
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Set-Location $projectRoot
    & .\mvnw.cmd -pl game-server -am install -DskipTests
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    if ($tunnelToken) {
        # cloudflared reads the token from the environment, so it stays out of the process list.
        $env:TUNNEL_TOKEN = $tunnelToken
        $tunnel = Start-Process cloudflared -ArgumentList "tunnel", "run" -NoNewWindow -PassThru
        Remove-Item Env:TUNNEL_TOKEN
    }
    else {
        Write-Host "CLOUDFLARE_TUNNEL_TOKEN is empty: the game runs only at http://127.0.0.1:8080/."
    }
    $env:SPRING_PROFILES_ACTIVE = "online"
    $env:GAME_SERVER_ADDRESS = "127.0.0.1"
    $env:GAME_SERVER_PORT = "8080"
    Set-Location (Join-Path $projectRoot "game-server")
    & ..\mvnw.cmd spring-boot:run
    exit $LASTEXITCODE
}
finally {
    if ($tunnel -and -not $tunnel.HasExited) {
        Stop-Process -Id $tunnel.Id
    }
    # Assigning an empty value removes the variable.
    $env:SPRING_PROFILES_ACTIVE = $previousProfile
    $env:GAME_SERVER_ADDRESS = $previousAddress
    $env:GAME_SERVER_PORT = $previousPort
    Pop-Location
}
