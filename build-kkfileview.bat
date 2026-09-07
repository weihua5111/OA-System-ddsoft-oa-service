@echo off
REM 构建kkFileView并复制到lib目录
REM 开发时间：2026-09-07
REM 作者：chenweihua

cd /d "%~dp0"
echo 当前目录: %CD%
echo 开始构建kkFileView...

REM 进入kkfileview目录
cd kkfileview

REM 执行Maven打包
echo 执行Maven打包命令...
call mvn -q -pl server -DskipTests package

if %errorlevel% neq 0 (
    echo 错误: Maven打包失败
    exit /b 1
)

REM 检查jar包是否生成
if not exist "server\target\kkFileView-5.0.2.jar" (
    echo 错误: jar包未生成
    exit /b 1
)

REM 创建lib目录
cd ..
if not exist "lib" mkdir lib

REM 复制jar包到lib目录
echo 复制jar包到lib目录...
copy /Y "kkfileview\server\target\kkFileView-5.0.2.jar" "lib\kkFileView-5.0.2.jar"

if %errorlevel% equ 0 (
    echo 构建成功: lib\kkFileView-5.0.2.jar
) else (
    echo 错误: 复制jar包失败
    exit /b 1
)

echo 完成
