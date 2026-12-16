@echo off
rem Finds or downloads Node.js, then scripts\play.mjs prepares and starts everything else.
rem ASCII only, and no PowerShell, so the script policy of Windows does not matter.
setlocal
title Ant Colony Wars
chcp 65001 >nul
set "NODE_VERSION=v22.24.0"
set "NODE_CHECK=const [a,b]=process.versions.node.split('.').map(Number);process.exit(a>22||(a===22&&b>=18)?0:1)"
pushd "%~dp0" || goto badfolder
if not exist "scripts\play.mjs" goto badfolder

set "NODE_EXE=node.exe"
"%NODE_EXE%" -e "%NODE_CHECK%" >nul 2>nul && goto play
rem A window opened before Node.js was installed still has the old PATH.
set "NODE_EXE=%ProgramFiles%\nodejs\node.exe"
"%NODE_EXE%" -e "%NODE_CHECK%" >nul 2>nul && goto play
set "NODE_EXE=.tools\node\node.exe"
"%NODE_EXE%" -e "%NODE_CHECK%" >nul 2>nul && goto play

set "CURL=%SystemRoot%\System32\curl.exe"
set "TAR=%SystemRoot%\System32\tar.exe"
if not exist "%CURL%" goto oldwindows
if not exist "%TAR%" goto oldwindows
set "NODE_ARCH=x64"
if /i "%PROCESSOR_ARCHITECTURE%"=="ARM64" set "NODE_ARCH=arm64"
if /i "%PROCESSOR_ARCHITEW6432%"=="ARM64" set "NODE_ARCH=arm64"
set "NODE_NAME=node-%NODE_VERSION%-win-%NODE_ARCH%"
set "NODE_URL=https://nodejs.org/dist/%NODE_VERSION%/%NODE_NAME%.zip"
echo Downloading Node.js %NODE_VERSION% into the game folder, only once...
if not exist .tools mkdir .tools
if exist .tools\node rmdir /s /q .tools\node
if exist ".tools\%NODE_NAME%" rmdir /s /q ".tools\%NODE_NAME%"
"%CURL%" -fL --retry 3 -o .tools\node.zip "%NODE_URL%" || "%CURL%" -fL --retry 3 --ssl-no-revoke -o .tools\node.zip "%NODE_URL%" || goto nodefailed
"%TAR%" -xf .tools\node.zip -C .tools || goto nodefailed
move /y ".tools\%NODE_NAME%" .tools\node >nul || goto nodefailed
del .tools\node.zip
"%NODE_EXE%" -e "%NODE_CHECK%" || goto nodefailed

:play
"%NODE_EXE%" scripts\play.mjs %*
set "RESULT=%ERRORLEVEL%"
popd
if not "%RESULT%"=="0" pause
exit /b %RESULT%

:badfolder
echo scripts\play.mjs was not found. Extract the whole ZIP file first, then run start.bat again.
pause
exit /b 1

:oldwindows
echo curl.exe or tar.exe was not found. Update Windows to Windows 10 version 1803 or newer,
echo or install Node.js 22 from https://nodejs.org/ and run start.bat again.
pause
exit /b 1

:nodefailed
echo Node.js could not be installed. Check the Internet connection and the antivirus, then run again.
echo You can also install Node.js 22 yourself from https://nodejs.org/.
pause
exit /b 1
