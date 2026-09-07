@echo off
REM 统一启动脚本：先启动kkFileView，再启动OA项目
REM 开发时间：2026-09-07
REM 作者：chenweihua

cd /d "%~dp0"
echo ========================================
echo OA系统统一启动脚本
echo ========================================
echo.

REM 1. 启动kkFileView
echo [1/2] 启动kkFileView服务...
call third-party\start-kkfileview.bat
if %errorlevel% neq 0 (
    echo 错误: kkFileView启动失败
    pause
    exit /b 1
)
echo.

REM 2. 等待kkFileView完全启动
echo [2/2] 等待kkFileView服务完全启动（15秒）...
timeout /t 15 /nobreak >nul
echo.

REM 3. 检查kkFileView服务状态
echo 检查kkFileView服务状态...
netstat -ano | findstr ":8012" >nul
if %errorlevel% equ 0 (
    echo ✓ kkFileView服务已启动，端口8012已监听
) else (
    echo ✗ kkFileView服务启动失败，端口8012未监听
    echo 请检查: third-party/kkfileview.log
    pause
    exit /b 1
)
echo.

REM 4. 启动OA项目
echo 启动OA项目...
echo 访问地址: http://localhost:8083
echo.
echo 提示：
echo - kkFileView服务将在后台运行
echo - OA项目关闭后需要手动关闭kkFileView
echo - 如需关闭kkFileView，请运行: stop-kkfileview.bat
echo.

REM 启动OA项目（这里需要根据实际启动方式调整）
REM 如果是Maven启动：
call mvn spring-boot:run -pl flowengine-server

REM 如果是IDE启动，请手动在IDE中启动flowengine-server模块
echo 请在IDE中启动flowengine-server模块
pause
