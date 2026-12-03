@echo off
setlocal
cd /d "%~dp0"

echo [Nexus] Installing Tauri CLI dependencies...
call npm install --no-audit --no-fund
if errorlevel 1 goto :fail

echo [Nexus] Building the Tauri desktop app and NSIS installer...
call npm run tauri build
if errorlevel 1 goto :fail

call node scripts\collect-artifacts.mjs
if errorlevel 1 goto :fail

echo.
echo [Nexus] Build finished. Artifacts are in the release folder.
if /i not "%~1"=="--no-pause" pause
exit /b 0

:fail
echo.
echo [Nexus] Build failed. Review the messages above.
if /i not "%~1"=="--no-pause" pause
exit /b 1
