@echo off
setlocal EnableDelayedExpansion
title Android APK Build Tool

:: Switch to the directory containing this script (project root)
cd /d "%~dp0"

:: Verify current directory is an Android Gradle project root
if not exist "gradlew.bat" goto ERR_NO_GRADLEW

:: Read versionName from the module so artifact reports stay in sync with Gradle.
set "APP_VERSION_NAME=unknown"
for /f "tokens=3 delims= " %%A in ('findstr /c:"versionName = " "app\build.gradle.kts" 2^>nul') do set "APP_VERSION_NAME=%%~A"

:: ====================================================================
:: Step 1: Select Build Type (Debug / Release)
:: ====================================================================
:CHOOSE_BUILD_TYPE
cls
echo ================================================================
echo                     Android APK Build Tool
echo ================================================================
echo.
echo   [1] Debug    / debug key    - Debuggable, not installable over release
echo   [2] Debug    / release key  - Debuggable, same signature as release
echo   [3] Release                 - Release key, R8 optimized   ^<- default
echo   [4] Clean                   - Remove build cache and artifacts
echo   [0] Exit
echo.
set "BUILD_CHOICE="
set /p "BUILD_CHOICE=Enter choice [1/2/3/4/0] (default: 3): "

if "%BUILD_CHOICE%"=="" set "BUILD_CHOICE=3"
if "%BUILD_CHOICE%"=="1" goto SET_DEBUG
if /i "%BUILD_CHOICE%"=="debug" goto SET_DEBUG
if /i "%BUILD_CHOICE%"=="d" goto SET_DEBUG
if "%BUILD_CHOICE%"=="2" goto SET_DEBUG_RELEASE
if /i "%BUILD_CHOICE%"=="dr" goto SET_DEBUG_RELEASE
if /i "%BUILD_CHOICE%"=="debug-release" goto SET_DEBUG_RELEASE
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
timeout /t 2 >nul
goto CHOOSE_BUILD_TYPE

:DO_CLEAN
echo.
echo ================================================================
echo [INFO] Running task: gradlew.bat clean
echo ================================================================
echo.
call gradlew.bat clean
if errorlevel 1 goto ERR_BUILD_FAILED

echo.
echo ================================================================
echo [SUCCESS] Project cleaned successfully!
echo ================================================================
echo.
pause
goto CHOOSE_BUILD_TYPE

:SET_DEBUG
set "BUILD_TYPE=debug"
set "BUILD_TYPE_NAME=Debug (Debug Key)"
set "GRADLE_TASK=assembleDebug"
goto START_BUILD

:SET_DEBUG_RELEASE
set "BUILD_TYPE=debug"
set "BUILD_TYPE_NAME=Debug (Release Key)"
set "GRADLE_TASK=assembleDebug -PsignDebugWithRelease=true"
goto START_BUILD

:SET_RELEASE
set "BUILD_TYPE=release"
set "BUILD_TYPE_NAME=Release"
set "GRADLE_TASK=assembleRelease"
goto START_BUILD

:: ====================================================================
:: Step 2: Run Gradle Build
:: ====================================================================
:START_BUILD
echo.
echo ================================================================
echo [INFO] Starting %BUILD_TYPE_NAME% build...
echo [INFO] Running task: gradlew.bat %GRADLE_TASK%
echo ================================================================
echo.

call gradlew.bat %GRADLE_TASK%
if errorlevel 1 goto ERR_BUILD_FAILED

:: ====================================================================
:: Locate Output APK File
:: ====================================================================
set "FOUND_APK="

REM 1. Check default standard path: app\build\outputs\apk\<buildType>\app-<buildType>.apk
if exist "app\build\outputs\apk\%BUILD_TYPE%\app-%BUILD_TYPE%.apk" (
    set "FOUND_APK=%CD%\app\build\outputs\apk\%BUILD_TYPE%\app-%BUILD_TYPE%.apk"
    goto APK_LOCATED
)

REM 2. Search for the latest matching APK in any build\outputs\apk directory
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
if exist "..\output" (
    copy /y "%FOUND_APK%" "..\output\" >nul 2>nul
    for /f "delims=" %%V in ('dir /b /a-d "app\build\outputs\apk\versioned\%BUILD_TYPE%\*.apk" 2^>nul') do (
        copy /y "app\build\outputs\apk\versioned\%BUILD_TYPE%\%%V" "..\output\" >nul 2>nul
    )
    echo [INFO] Copied APK to root output directory: ..\output\
)

:: Versioned archive from copy*ApkWithVersion in app\build.gradle.kts.
set "VERSIONED_APK=%CD%\app\build\outputs\apk\versioned\%BUILD_TYPE%\Nexus-%BUILD_TYPE%-v%APP_VERSION_NAME%.apk"
if exist "!VERSIONED_APK!" (
    echo [INFO] Versioned APK: !VERSIONED_APK!
) else (
    echo [WARN] Versioned APK not found: !VERSIONED_APK!
)

echo [INFO] ABIs in package:
if exist "%~dp0..\scripts\apk_report.ps1" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\apk_report.ps1" "%FOUND_APK%"
) else (
    echo        [WARN] scripts\apk_report.ps1 not found, skipping ABI report.
)

:: Signer certificate fingerprint (newest build-tools\*\apksigner.bat).
set "BUILD_TOOLS=%LOCALAPPDATA%\Android\Sdk\build-tools"
if exist "%BUILD_TOOLS%" (
    for /f "delims=" %%D in ('dir /b /o:-n "%BUILD_TOOLS%" 2^>nul') do (
        if exist "%BUILD_TOOLS%\%%D\apksigner.bat" (
            echo [INFO] Signer certificate:
            call "%BUILD_TOOLS%\%%D\apksigner.bat" verify --print-certs "%FOUND_APK%" 2>nul | findstr /i "Signer #1 certificate DN"
            goto SIGNED_SHOWN
        )
    )
)
:SIGNED_SHOWN
echo ================================================================
echo.
goto SUCCESS_EXIT

:: ====================================================================
:: Helper: Validate candidate APK file
:: ====================================================================
:CHECK_APK_CANDIDATE
set "CURRENT_FILE=%~1"
echo "%CURRENT_FILE%" | findstr /i "\\build\\outputs\\apk\\" >nul || exit /b
echo "%CURRENT_FILE%" | findstr /i "%BUILD_TYPE%" >nul || exit /b
echo "%CURRENT_FILE%" | findstr /i "androidTest unaligned -test" >nul && exit /b
set "FOUND_APK=%CURRENT_FILE%"
exit /b

:: ====================================================================
:: Error Handlers
:: ====================================================================
:ERR_NO_GRADLEW
echo.
echo ================================================================
echo [ERROR] gradlew.bat not found in the current directory!
echo Cause:  Current directory is not a valid Android Gradle project root.
echo Action: Place and run this script in the root directory containing gradlew.bat.
echo ================================================================
goto ERROR_EXIT

:ERR_BUILD_FAILED
echo.
echo ================================================================
echo [ERROR] Gradle build failed!
echo Cause:  Build task terminated with errors. Check the logs above.
echo ================================================================
goto ERROR_EXIT

:ERR_NO_APK
echo.
echo ================================================================
echo [ERROR] Build completed, but no %BUILD_TYPE_NAME% APK file was found!
echo Action: Check build.gradle output directories and naming configuration.
echo ================================================================
goto ERROR_EXIT

:: ====================================================================
:: Exit Handlers
:: ====================================================================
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
