@echo off
REM Start kkFileView service
REM Development date: 2026-09-07
REM Author: chenweihua

set SCRIPT_DIR=%~dp0
set KKFILEVIEW_DIR=%SCRIPT_DIR%third-party
cd /d "%KKFILEVIEW_DIR%"
echo Current directory: %CD%
echo Starting kkFileView service...

REM Check if jar exists
if not exist "kkFileView-5.0.2.jar" (
    echo ERROR: kkFileView-5.0.2.jar not found
    echo Please build kkFileView first: cd .. && build-kkfileview.bat
    pause
    exit /b 1
)

REM Check if LibreOffice is installed
echo Checking LibreOffice installation...
if exist "C:\Program Files\LibreOffice\program\soffice.exe" (
    echo LibreOffice found at: C:\Program Files\LibreOffice
) else if exist "C:\Program Files (x86)\LibreOffice\program\soffice.exe" (
    echo LibreOffice found at: C:\Program Files (x86)\LibreOffice
) else (
    echo WARNING: LibreOffice not found in standard locations
    echo kkFileView will try to use default Office preview (PDF mode)
    echo Office preview may not work properly
    echo.
    echo To enable full Office preview, install LibreOffice from: https://www.libreoffice.org/
)

REM Check if port 8012 is already in use
netstat -ano | findstr ":8012" >nul
if %errorlevel% equ 0 (
    echo WARNING: Port 8012 is already in use, kkFileView may be running
    echo To restart, please run stop-kkfileview.bat first
    pause
    exit /b 1
)

REM Start kkFileView
echo Starting: java -jar kkFileView-5.0.2.jar
start "kkFileView" java -jar "%KKFILEVIEW_DIR%kkFileView-5.0.2.jar"
echo kkFileView service startup command executed

REM Wait and check if service started successfully
echo Waiting for kkFileView service to start...
timeout /t 10 /nobreak >nul

REM Check if port 8012 is listening
netstat -ano | findstr ":8012" >nul
if %errorlevel% equ 0 (
    echo kkFileView service started successfully, port 8012 is listening
) else (
    echo WARNING: kkFileView service may have failed to start, please check logs
)

pause
