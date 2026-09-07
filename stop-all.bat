@echo off
REM Unified stop script: stop kkFileView
REM Development date: 2026-09-07
REM Author: chenweihua

cd /d "%~dp0"
echo ========================================
echo OA System Unified Stop Script
echo ========================================
echo.

REM 1. Stop kkFileView
echo [1/1] Stopping kkFileView service...
call stop-kkfileview.bat
echo.

REM 2. Done
echo All services stopped
echo.
pause
