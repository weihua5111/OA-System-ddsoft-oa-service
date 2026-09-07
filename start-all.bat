@echo off
REM Unified startup script: start kkFileView first, then OA project
REM Development date: 2026-09-07
REM Author: chenweihua

cd /d "%~dp0"
echo ========================================
echo OA System Unified Startup Script
echo ========================================
echo.

REM 1. Start kkFileView
echo [1/2] Starting kkFileView service...
cd third-party
call start-kkfileview.bat
cd ..
if %errorlevel% neq 0 (
    echo ERROR: kkFileView startup failed
    pause
    exit /b 1
)
echo.

REM 2. Wait for kkFileView to fully start
echo [2/2] Waiting for kkFileView service to fully start (15 seconds)...
timeout /t 15 /nobreak >nul
echo.

REM 3. Check kkFileView service status
echo Checking kkFileView service status...
netstat -ano | findstr ":8012" >nul
if %errorlevel% equ 0 (
    echo kkFileView service started successfully, port 8012 is listening
) else (
    echo ERROR: kkFileView service startup failed, port 8012 not listening
    echo Please check: third-party/kkfileview.log
    pause
    exit /b 1
)
echo.

REM 4. Start OA project
echo Starting OA project...
echo Access URL: http://localhost:8083
echo.
echo Notes:
echo - kkFileView service is running in background
echo - Please manually start flowengine-server module in IDE
echo - To stop kkFileView, run: stop-kkfileview.bat
echo.

echo Please start flowengine-server module in IDE
pause
