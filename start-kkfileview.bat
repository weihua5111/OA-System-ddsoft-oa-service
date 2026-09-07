@echo off
REM 启动kkFileView服务
REM 开发时间：2026-09-07
REM 作者：chenweihua

cd /d "%~dp0"
echo 正在启动kkFileView服务...
cd kkfileview
start "kkFileView" cmd /c "mvn spring-boot:run -pl server"
echo kkFileView服务启动命令已执行
