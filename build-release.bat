@echo off
setlocal EnableExtensions
title Nexus Release Builder
cd /d "%~dp0"

set "TARGET=all"
set "NO_PAUSE="

:parse_args
if "%~1"=="" goto args_done
if /i "%~1"=="--no-pause" (
    set "NO_PAUSE=1"
) else if /i "%~1"=="all" (
    set "TARGET=all"
) else if /i "%~1"=="desktop" (
    set "TARGET=desktop"
) else if /i "%~1"=="android" (
    set "TARGET=android"
) else if /i "%~1"=="--help" (
    goto usage
) else if /i "%~1"=="-h" (
    goto usage
) else (
    echo [ERROR] Unknown option: %~1
    goto usage_error
)
shift
goto parse_args

:usage
set "USAGE_EXIT=0"
goto print_usage

:usage_error
echo.
set "USAGE_EXIT=2"

:print_usage
echo Usage: build-release.bat [all^|desktop^|android] [--no-pause]
echo.
echo   all      Build the desktop installer and the Android release APK (default)
echo   desktop  Build only the Windows desktop portable exe and Inno Setup installer
echo   android  Build only the signed Android release APK
echo.
echo   --no-pause  Do not wait for a key press when the build finishes
exit /b %USAGE_EXIT%

:args_done
echo ================================================================
echo   Nexus Release Builder
echo   Target: %TARGET%
echo ================================================================
echo.

if /i "%TARGET%"=="all" goto build_all
if /i "%TARGET%"=="desktop" goto build_desktop_only
goto build_android_only

:build_all
call :build_desktop
if errorlevel 1 goto fail
set "DESKTOP_DONE=1"
call :build_android
if errorlevel 1 goto fail
set "ANDROID_DONE=1"
goto summary

:build_desktop_only
call :build_desktop
if errorlevel 1 goto fail
set "DESKTOP_DONE=1"
goto summary

:build_android_only
call :build_android
if errorlevel 1 goto fail
set "ANDROID_DONE=1"
goto summary

:: --------------------------------------------------------------------
:: Desktop: frontend + Tauri exe + Inno Setup installer
:: --------------------------------------------------------------------
:build_desktop
echo [Nexus] === Desktop release ===
pushd "desktop" || exit /b 1
if not exist "node_modules\.bin\tauri.cmd" (
    echo [Nexus] Installing desktop dependencies...
    call npm install --no-audit --no-fund
    if errorlevel 1 goto desktop_fail
)
echo [Nexus] Building desktop app and installer...
call npm run package
if errorlevel 1 goto desktop_fail
popd
exit /b 0

:desktop_fail
popd
exit /b 1

:: --------------------------------------------------------------------
:: Android: signed release APK (versioned copy produced by Gradle)
:: --------------------------------------------------------------------
:build_android
echo.
echo [Nexus] === Android release ===
pushd "android" || exit /b 1
call ".\gradlew.bat" assembleRelease
if errorlevel 1 goto android_fail
popd
exit /b 0

:android_fail
popd
exit /b 1

:summary
echo.
echo ================================================================
echo   Build finished
echo ================================================================
if not defined DESKTOP_DONE goto summary_android
if exist "desktop\release\Nexus.exe" echo [Desktop] %CD%\desktop\release\Nexus.exe
for %%F in ("desktop\release\*_x64-setup.exe") do if exist "%%~fF" echo [Desktop] %%~fF

:summary_android
if not defined ANDROID_DONE goto summary_done
set "ANDROID_VERSION="
for /f "tokens=4 delims= " %%A in ('findstr /c:"val appVersionName = " "android\app\build.gradle.kts"') do set "ANDROID_VERSION=%%~A"
if not defined ANDROID_VERSION goto summary_done
set "ANDROID_APK=%CD%\android\app\build\outputs\apk\versioned\release\Nexus-release-v%ANDROID_VERSION%.apk"
if exist "%ANDROID_APK%" echo [Android] %ANDROID_APK%

:summary_done
echo.
echo [Nexus] Done.
if not defined NO_PAUSE pause
exit /b 0

:fail
echo.
echo [ERROR] Build failed. Review the messages above.
if not defined NO_PAUSE pause
exit /b 1
