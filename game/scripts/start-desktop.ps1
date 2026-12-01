$ErrorActionPreference = "Stop"

$projectRoot = Split-Path $PSScriptRoot -Parent
Push-Location $projectRoot
try {
    & .\mvnw.cmd -q -DskipTests install
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }

    $classpathFile = Join-Path $projectRoot "game-desktop\target\desktop.classpath"
    & .\mvnw.cmd -q -f game-desktop\pom.xml dependency:build-classpath "-DincludeScope=runtime" "-Dmdep.outputFile=$classpathFile"
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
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
