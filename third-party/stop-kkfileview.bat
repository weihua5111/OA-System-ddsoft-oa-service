@echo off
REM Stop kkFileView service
REM Development date: 2026-09-07
REM Author: chenweihua

set SCRIPT_DIR=%~dp0
cd /d "%SCRIPT_DIR%"
echo Current directory: %CD%
echo Stopping kkFileView service...

REM Check if port 8012 is in use
netstat -ano | findstr ":8012" >nul
if %errorlevel% neq 0 (
    echo Port 8012 is not in use, kkFileView may not be running
    exit /b 0
)

REM Find process ID using port 8012
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":8012"') do (
    set PID=%%a
    goto :found_pid
)

:found_pid
if defined PID (
    echo Found process using port 8012: %PID%
    taskkill /F /PID %PID%
    if %errorlevel% equ 0 (
        echo kkFileView service stopped (PID: %PID%)
    ) else (
        echo ERROR: Cannot terminate process %PID%
    )
) else (
    echo No process found using port 8012
)

REM Check if port is released
timeout /t 2 /nobreak >nul
netstat -ano | findstr ":8012" >nul
if %errorlevel% neq 0 (
    echo Port 8012 has been released
) else (
    echo WARNING: Port 8012 may still be in use
)
