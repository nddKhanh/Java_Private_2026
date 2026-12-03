param(
    [switch]$Rebuild
)

$ErrorActionPreference = "Stop"

$projectRoot = Split-Path $PSScriptRoot -Parent
Push-Location $projectRoot
try {
    # Maven runs only when the Desktop or a module it uses changed since the last build.
    $classpathFile = Join-Path $projectRoot "game-desktop\target\desktop.classpath"
    $upToDate = -not $Rebuild -and (Test-Path $classpathFile)
    if ($upToDate) {
        $builtAt = [System.IO.File]::GetLastWriteTimeUtc($classpathFile)
        $files = @(Join-Path $projectRoot "pom.xml")
        foreach ($module in "game-core", "game-client-java", "game-runner", "game-server", "game-desktop") {
            $files += Join-Path $projectRoot "$module\pom.xml"
            $files += [System.IO.Directory]::EnumerateFiles((Join-Path $projectRoot "$module\src\main"), "*", "AllDirectories")
        }
        $upToDate = -not ($files | Where-Object { [System.IO.File]::GetLastWriteTimeUtc($_) -gt $builtAt } | Select-Object -First 1)
    }
    if (-not $upToDate) {
        $startedAt = (Get-Date).ToUniversalTime()
        & .\mvnw.cmd -q -DskipTests -pl game-desktop -am install
        if ($LASTEXITCODE -ne 0) {
            exit $LASTEXITCODE
        }

        & .\mvnw.cmd -q -f game-desktop\pom.xml dependency:build-classpath "-DincludeScope=runtime" "-Dmdep.outputFile=$classpathFile"
        if ($LASTEXITCODE -ne 0) {
            exit $LASTEXITCODE
        }
        # A file saved during the build is newer than this time and triggers the next build.
        [System.IO.File]::SetLastWriteTimeUtc($classpathFile, $startedAt)
    }

    # Runs from the project root so the default project folder is student-bot-template.
    $classpath = (Join-Path $projectRoot "game-desktop\target\classes") + [System.IO.Path]::PathSeparator + (Get-Content -Raw $classpathFile).Trim()
    [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
    & java "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp $classpath com.antcolonywars.desktop.DesktopMain
    exit $LASTEXITCODE
}
finally {
    Pop-Location
}
