$ErrorActionPreference = "Stop"

# Builds ant-colony-wars-windows.zip: Desktop with its own Java, the bot project and a launcher for the online game.
$projectRoot = (Resolve-Path (Split-Path $PSScriptRoot -Parent)).Path
$target = Join-Path $projectRoot "game-desktop\target"
$stage = Join-Path $target "game-zip\ant-colony-wars"
$zip = Join-Path $target "ant-colony-wars-windows.zip"
$onlineUrl = "https://ant-colony-wars.duckdns.org"

& (Join-Path $PSScriptRoot "package-desktop.ps1")
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$stageRoot = Join-Path $target "game-zip"
if (Test-Path -LiteralPath $stageRoot) {
    Remove-Item -LiteralPath $stageRoot -Recurse -Force
}
New-Item -ItemType Directory -Path $stage | Out-Null

Copy-Item -LiteralPath (Join-Path $target "package\AntColonyDesktop") -Destination (Join-Path $stage "Desktop") -Recurse

# The bot project builds with the bundled SDK jars, so IntelliJ only downloads Jackson.
$bot = Join-Path $stage "student-bot-template"
$lib = Join-Path $bot "lib"
New-Item -ItemType Directory -Path (Join-Path $bot "src\main\java"), $lib | Out-Null
Copy-Item -LiteralPath (Join-Path $projectRoot "student-bot-template\src\main\java\Main.java") -Destination (Join-Path $bot "src\main\java")
Copy-Item -LiteralPath (Join-Path $projectRoot "game-client-java\target\game-client-java-0.1.0-SNAPSHOT.jar") -Destination (Join-Path $lib "game-client-java.jar")
Copy-Item -LiteralPath (Join-Path $projectRoot "game-core\target\game-core-0.1.0-SNAPSHOT.jar") -Destination (Join-Path $lib "game-core.jar")

$jackson = Get-ChildItem (Join-Path $target "jpackage-input") -Filter "jackson-databind-*.jar" | Select-Object -First 1
if (-not $jackson -or $jackson.Name -notmatch '^jackson-databind-(.+)\.jar$') {
    throw "jackson-databind was not found among the Desktop dependencies."
}
$jacksonVersion = $Matches[1]

$pom = @"
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <groupId>com.antcolonywars</groupId>
    <artifactId>student-bot-template</artifactId>
    <version>1.0</version>

    <properties>
        <maven.compiler.release>21</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    </properties>

    <dependencies>
        <dependency>
            <groupId>com.antcolonywars</groupId>
            <artifactId>game-client-java</artifactId>
            <version>1.0</version>
            <scope>system</scope>
            <systemPath>`${project.basedir}/lib/game-client-java.jar</systemPath>
        </dependency>
        <dependency>
            <groupId>com.antcolonywars</groupId>
            <artifactId>game-core</artifactId>
            <version>1.0</version>
            <scope>system</scope>
            <systemPath>`${project.basedir}/lib/game-core.jar</systemPath>
        </dependency>
        <dependency>
            <groupId>com.fasterxml.jackson.core</groupId>
            <artifactId>jackson-databind</artifactId>
            <version>$jacksonVersion</version>
        </dependency>
    </dependencies>
</project>
"@
[System.IO.File]::WriteAllText((Join-Path $bot "pom.xml"), $pom)

$launcher = @"
@echo off
cd /d "%~dp0"
start "" "$onlineUrl"
"Desktop\AntColonyDesktop.exe"
pause
"@
[System.IO.File]::WriteAllText((Join-Path $stage "Choi-online.bat"), $launcher.Replace("`n", "`r`n"))

$readme = @"
Ant Colony Wars - chơi online

1. Nhấp đúp Choi-online.bat.
2. Nếu Windows hiện "Windows protected your PC", bấm More info.
3. Bấm Run anyway.
4. Chờ cửa sổ đen in dòng "Desktop đã sẵn sàng" và để nguyên cửa sổ này.
5. Trên trang $onlineUrl vừa tự mở, nhập tên đăng nhập ở khung Đăng ký.
6. Nhập mật khẩu.
7. Bấm Tạo tài khoản.
8. Bấm Tạo trận để mở phòng mới.
   Muốn vào phòng của bạn bè thì bấm Tìm trận thay cho bước này, rồi nhập mã trận bạn bè gửi.
9. Mở IntelliJ IDEA.
10. Chọn File -> Open.
11. Chọn thư mục student-bot-template trong thư mục này rồi bấm OK.
12. Nếu IntelliJ hỏi JDK, chọn tải JDK 21.
13. Viết code trong src\main\java\Main.java và lưu (Ctrl+S).
14. Trên trang trận đấu, bấm Chạy.

Luật chơi và mọi lệnh:https://github.com/nddKhanh/Java_Private_2026/blob/ant-colony-wars/docs/GUIDE.md
"@
[System.IO.File]::WriteAllText((Join-Path $stage "HUONG-DAN.txt"), $readme.Replace("`n", "`r`n"))

if (Test-Path -LiteralPath $zip) {
    Remove-Item -LiteralPath $zip -Force
}
Compress-Archive -Path $stage -DestinationPath $zip
Write-Host "Game package: $zip"
exit 0
