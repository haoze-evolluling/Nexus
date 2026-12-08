@echo off
setlocal EnableDelayedExpansion
title Nexus APK Build Tool

rem ================================================================
rem  Nexus Android APK Build Tool
rem  Interactive menu around gradlew assemble tasks.
rem ================================================================

cd /d "%~dp0"

rem ---- Project checks ---------------------------------------------
if not exist "gradlew.bat" goto ERR_NOT_PROJECT
if not exist "app\build.gradle.kts" goto ERR_NOT_PROJECT
where java >nul 2>&1
if errorlevel 1 if not defined JAVA_HOME goto ERR_NO_JAVA

rem ---- App version ------------------------------------------------
set "APP_VERSION_NAME=unknown"
for /f "tokens=3 delims== " %%A in ('findstr /c:"val appVersionName = " "app\build.gradle.kts" 2^>nul') do set "APP_VERSION_NAME=%%~A"

rem ---- Menu -------------------------------------------------------
:CHOOSE_BUILD_TYPE
cls
echo ================================================================
echo                     Nexus APK Build Tool
echo ================================================================
echo.
echo   [1] Debug    / debug key    - Debuggable, debug signature
echo   [2] Debug    / release key  - Debuggable, same signature as release
echo   [3] Release  / release key  - R8 minified, signed release   ^<- default
echo   [4] Clean                   - Remove build cache and artifacts
echo   [0] Exit
echo.
set "BUILD_CHOICE="
set /p "BUILD_CHOICE=Enter choice [1/2/3/4/0] (default: 3): "

if "%BUILD_CHOICE%"=="" set "BUILD_CHOICE=3"
if "%BUILD_CHOICE%"=="1" goto SET_DEBUG_DEBUGKEY
if /i "%BUILD_CHOICE%"=="debug" goto SET_DEBUG_DEBUGKEY
if /i "%BUILD_CHOICE%"=="d" goto SET_DEBUG_DEBUGKEY
if "%BUILD_CHOICE%"=="2" goto SET_DEBUG_RELEASEKEY
if /i "%BUILD_CHOICE%"=="dr" goto SET_DEBUG_RELEASEKEY
if /i "%BUILD_CHOICE%"=="debug-release" goto SET_DEBUG_RELEASEKEY
if "%BUILD_CHOICE%"=="3" goto SET_RELEASE
if /i "%BUILD_CHOICE%"=="release" goto SET_RELEASE
if /i "%BUILD_CHOICE%"=="r" goto SET_RELEASE
if "%BUILD_CHOICE%"=="4" goto DO_CLEAN
if /i "%BUILD_CHOICE%"=="clean" goto DO_CLEAN
if /i "%BUILD_CHOICE%"=="c" goto DO_CLEAN
if "%BUILD_CHOICE%"=="0" goto EXIT_SCRIPT
if /i "%BUILD_CHOICE%"=="q" goto EXIT_SCRIPT
if /i "%BUILD_CHOICE%"=="exit" goto EXIT_SCRIPT

echo.
echo [WARN] Invalid choice: "%BUILD_CHOICE%", please try again.
ping -n 3 127.0.0.1 >nul
goto CHOOSE_BUILD_TYPE

:DO_CLEAN
echo.
echo ================================================================
echo [INFO] Cleaning: gradlew clean
echo ================================================================
echo.
call "%~dp0gradlew.bat" clean
if errorlevel 1 goto ERR_CLEAN_FAILED
echo.
echo [SUCCESS] Clean finished. Build cache and APK outputs removed.
echo ================================================================
pause
goto CHOOSE_BUILD_TYPE

:SET_DEBUG_DEBUGKEY
set "BUILD_TYPE=debug"
set "BUILD_TYPE_NAME=Debug (Debug Key)"
set "BUILD_ARGS=:app:assembleDebug -PsignDebugWithRelease=false"
set "APK_DIR=app\build\outputs\apk\debug"
set "APK_NAME=app-debug.apk"
goto START_BUILD

:SET_DEBUG_RELEASEKEY
set "BUILD_TYPE=debug"
set "BUILD_TYPE_NAME=Debug (Release Key)"
set "BUILD_ARGS=:app:assembleDebug -PsignDebugWithRelease=true"
set "APK_DIR=app\build\outputs\apk\debug"
set "APK_NAME=app-debug.apk"
goto START_BUILD

:SET_RELEASE
set "BUILD_TYPE=release"
set "BUILD_TYPE_NAME=Release (Release Key)"
set "BUILD_ARGS=:app:assembleRelease"
set "APK_DIR=app\build\outputs\apk\release"
set "APK_NAME=app-release.apk"
goto START_BUILD

:START_BUILD
echo.
echo ================================================================
echo [INFO] Starting %BUILD_TYPE_NAME% build...
echo [INFO] Running task: gradlew.bat %BUILD_ARGS%
echo ================================================================
echo.

call "%~dp0gradlew.bat" %BUILD_ARGS%
if errorlevel 1 goto ERR_BUILD_FAILED

set "FOUND_APK=%CD%\%APK_DIR%\%APK_NAME%"
if exist "%FOUND_APK%" goto APK_LOCATED

rem Fallback: search the build outputs for the newest matching APK.
set "FOUND_APK="
for /f "delims=" %%F in ('dir /b /s /o:-d *.apk 2^>nul') do (
    call :CHECK_APK_CANDIDATE "%%F"
    if defined FOUND_APK goto APK_LOCATED
)

:APK_LOCATED
if not defined FOUND_APK goto ERR_NO_APK

echo.
echo ================================================================
echo [SUCCESS] %BUILD_TYPE_NAME% build completed successfully!
echo [INFO] Located APK: %FOUND_APK%
for %%F in ("%FOUND_APK%") do echo [INFO] Size: %%~zF bytes
echo [INFO] Version: %APP_VERSION_NAME%
echo [INFO] ABIs in package:
if exist "%~dp0..\scripts\apk_report.ps1" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\apk_report.ps1" "%FOUND_APK%"
) else (
    echo        [WARN] scripts\apk_report.ps1 not found, skipping ABI report.
)
set "VERSIONED_APK=%CD%\app\build\outputs\apk\versioned\%BUILD_TYPE%\Nexus-%BUILD_TYPE%-v%APP_VERSION_NAME%.apk"
if exist "!VERSIONED_APK!" (
    echo [INFO] Versioned APK: !VERSIONED_APK!
) else (
    echo [WARN] Versioned APK not found: !VERSIONED_APK!
)
echo ================================================================
echo.

set "BUILD_TOOLS=%LOCALAPPDATA%\Android\Sdk\build-tools"
if exist "%BUILD_TOOLS%" (
    for /f "delims=" %%D in ('dir /b /o:-n "%BUILD_TOOLS%" 2^>nul') do (
        if exist "%BUILD_TOOLS%\%%D\apksigner.bat" (
            echo [INFO] Signer certificate:
            call "%BUILD_TOOLS%\%%D\apksigner.bat" verify --print-certs "%FOUND_APK%" 2>nul | findstr /i /c:"Signer #1 certificate DN"
            goto SIGNED_SHOWN
        )
    )
)
:SIGNED_SHOWN
goto SUCCESS_EXIT

:CHECK_APK_CANDIDATE
set "CURRENT_FILE=%~1"
echo "%CURRENT_FILE%" | findstr /i "\\build\\outputs\\apk\\" >nul || exit /b
echo "%CURRENT_FILE%" | findstr /i "%BUILD_TYPE%" >nul || exit /b
echo "%CURRENT_FILE%" | findstr /i "androidTest unaligned -test" >nul && exit /b
set "FOUND_APK=%CURRENT_FILE%"
exit /b

:ERR_NOT_PROJECT
echo.
echo ================================================================
echo [ERROR] Not a valid Nexus Android project root.
echo Cause:  gradlew.bat or app\build.gradle.kts was not found.
echo Action: Run this script from the android\ directory.
echo ================================================================
goto ERROR_EXIT

:ERR_NO_JAVA
echo.
echo ================================================================
echo [ERROR] Java not found.
echo Cause:  'java' was not found in PATH and JAVA_HOME is not set.
echo Action: Install JDK 17+ and retry.
echo ================================================================
goto ERROR_EXIT

:ERR_CLEAN_FAILED
echo.
echo ================================================================
echo [ERROR] Clean failed.
echo Cause:  'gradlew clean' returned an error.
echo Action: Close Android Studio / Gradle daemons and retry.
echo ================================================================
goto ERROR_EXIT

:ERR_BUILD_FAILED
echo.
echo ================================================================
echo [ERROR] Build failed.
echo Cause:  gradlew.bat %BUILD_ARGS% returned a non-zero exit code.
echo Action: Check the build output above. Common checks:
echo           1. Check signing config: Nexus-keystore\keystore.properties
echo           2. Gradle cache may be broken - try option [4] Clean
echo ================================================================
goto ERROR_EXIT

:ERR_NO_APK
echo.
echo ================================================================
echo [ERROR] Build completed, but no APK file was found.
echo Cause:  No %BUILD_TYPE_NAME% APK was found in the build outputs.
echo Action: Check whether the Gradle output path changed.
echo ================================================================
goto ERROR_EXIT

:SUCCESS_EXIT
echo.
echo ================================================================
echo [INFO] Done. Press any key to exit...
echo ================================================================
pause >nul
exit /b 0

:ERROR_EXIT
echo.
echo ================================================================
echo [INFO] Execution aborted due to errors. Press any key to exit...
echo ================================================================
pause >nul
exit /b 1

:EXIT_SCRIPT
echo.
echo [INFO] Operation cancelled by user. Exiting...
exit /b 0
