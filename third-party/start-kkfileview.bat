@echo off
REM 启动kkFileView服务
REM 开发时间：2026-09-07
REM 作者：chenweihua

cd /d "%~dp0"
echo 当前目录: %CD%
echo 正在启动kkFileView服务...

REM 检查jar包是否存在
if not exist "lib\kkFileView-5.0.2.jar" (
    echo 错误: lib\kkFileView-5.0.2.jar 不存在
    echo 请先编译kkFileView: cd ..\kkfileview ^&^& mvn -q -pl server -DskipTests package
    echo 然后将kkfileview\server\target\kkFileView-5.0.2.jar 复制到 third-party\lib\ 目录
    exit /b 1
)

REM 检查8012端口是否已被占用
netstat -ano | findstr ":8012" >nul
if %errorlevel% equ 0 (
    echo 警告: 8012端口已被占用，kkFileView可能已在运行
    echo 如需重启，请先运行 stop-kkfileview.bat
    exit /b 1
)

REM 启动kkFileView
echo 启动命令: java -jar lib\kkFileView-5.0.2.jar
start "kkFileView" java -jar lib\kkFileView-5.0.2.jar
echo kkFileView服务启动命令已执行

REM 等待并检查服务是否启动成功
echo 等待kkFileView服务启动...
timeout /t 10 /nobreak >nul

REM 检查8012端口是否已启动
netstat -ano | findstr ":8012" >nul
if %errorlevel% equ 0 (
    echo kkFileView服务启动成功，端口8012已监听
) else (
    echo 警告: kkFileView服务可能启动失败，请检查日志
)
