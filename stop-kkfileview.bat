@echo off
REM 停止kkFileView服务
REM 开发时间：2026-09-07
REM 作者：chenweihua

cd /d "%~dp0"
echo 正在停止kkFileView服务...
taskkill /F /IM java.exe /FI "WINDOWTITLE eq mvn spring-boot:run*" 2>nul
if %errorlevel% equ 0 (
    echo kkFileView服务已停止
) else (
    echo 未找到kkFileView进程
)
