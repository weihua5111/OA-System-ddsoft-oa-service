@echo off
REM 停止kkFileView服务
REM 开发时间：2026-09-07
REM 作者：chenweihua

cd /d "%~dp0"
echo 当前目录: %CD%
echo 正在停止kkFileView服务...

REM 检查官方发行包是否存在
if exist "kkfileview-release\bin\stop.sh" (
    echo 使用官方停止脚本...
    cd kkfileview-release\bin
    call stop.sh
    cd ..\..
) else (
    echo 未找到官方停止脚本，使用端口检查方式停止
)

REM 检查8012端口是否被占用
netstat -ano | findstr ":8012" >nul
if %errorlevel% neq 0 (
    echo 8012端口未被占用，kkFileView可能未运行
    exit /b 0
)

REM 查找占用8012端口的进程ID
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":8012"') do (
    set PID=%%a
    goto :found_pid
)

:found_pid
if defined PID (
    echo 找到占用8012端口的进程ID: %PID%
    taskkill /F /PID %PID%
    if %errorlevel% equ 0 (
        echo kkFileView服务已停止 (PID: %PID%)
    ) else (
        echo 错误: 无法终止进程 %PID%
    )
) else (
    echo 未找到占用8012端口的进程
)

REM 再次检查端口是否已释放
timeout /t 2 /nobreak >nul
netstat -ano | findstr ":8012" >nul
if %errorlevel% neq 0 (
    echo 端口8012已释放
) else (
    echo 警告: 端口8012可能仍未释放
)
