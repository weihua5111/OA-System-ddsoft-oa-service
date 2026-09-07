@echo off
REM 统一停止脚本：先关闭OA项目，再关闭kkFileView
REM 开发时间：2026-09-07
REM 作者：chenweihua

cd /d "%~dp0"
echo ========================================
echo OA系统统一停止脚本
echo ========================================
echo.

REM 1. 停止kkFileView
echo [1/2] 停止kkFileView服务...
call third-party\stop-kkfileview.bat
echo.

REM 2. 完成
echo 所有服务已停止
echo.
pause
