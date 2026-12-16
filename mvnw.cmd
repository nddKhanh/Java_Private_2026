@echo off
rem Downloads Maven once with the curl and tar of Windows, then runs it. No PowerShell script is involved.
setlocal
set "MAVEN_HOME="
set "MVN_VERSION=3.9.9"
set "MVN_DIR=%~dp0.mvn"
set "MVN_CMD=%MVN_DIR%\apache-maven\bin\mvn.cmd"
if exist "%MVN_CMD%" goto run

set "CURL=%SystemRoot%\System32\curl.exe"
set "TAR=%SystemRoot%\System32\tar.exe"
if not exist "%CURL%" goto oldwindows
if not exist "%TAR%" goto oldwindows
echo Downloading Maven %MVN_VERSION%...
if not exist "%MVN_DIR%" mkdir "%MVN_DIR%"
rem Relative paths: tar cannot open absolute paths with Vietnamese letters.
pushd "%MVN_DIR%" || goto failed
if exist unpack rmdir /s /q unpack
if exist apache-maven rmdir /s /q apache-maven
set "MVN_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MVN_VERSION%/apache-maven-%MVN_VERSION%-bin.zip"
"%CURL%" -fL --retry 3 -o maven.zip "%MVN_URL%" || "%CURL%" -fL --retry 3 --ssl-no-revoke -o maven.zip "%MVN_URL%" || goto failedpop
mkdir unpack
"%TAR%" -xf maven.zip -C unpack || goto failedpop
move /y "unpack\apache-maven-%MVN_VERSION%" apache-maven >nul || goto failedpop
rmdir unpack
del maven.zip
popd
if not exist "%MVN_CMD%" goto failed

:run
call "%MVN_CMD%" %*
exit /b %ERRORLEVEL%

:oldwindows
echo curl.exe or tar.exe was not found. Update Windows to Windows 10 version 1803 or newer.
exit /b 1

:failedpop
popd
:failed
echo Maven could not be downloaded. Check the Internet connection and the antivirus, then run again.
exit /b 1
