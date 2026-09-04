@echo off
chcp 65001 >nul
REM FlowEngine 编译性能监控脚本
REM 创建日期：2026-09-04
REM 作者：陈伟华

echo ========================================
echo FlowEngine 编译性能监控
echo ========================================
echo.

set START_TIME=%TIME%
echo 开始时间: %START_TIME%
echo.

echo [1/3] 全量编译测试（validate）
echo -----------------------------------
.\mvnw.cmd clean validate -DskipTests
if %ERRORLEVEL% neq 0 (
    echo 全量编译失败！
    exit /b 1
)
set END_TIME=%TIME%
echo 全量编译完成: %START_TIME% - %END_TIME%
echo.

echo [2/3] 增量编译测试（单模块）
echo -----------------------------------
.\mvnw.cmd -pl flowengine-lightweight -am compile -DskipTests
if %ERRORLEVEL% neq 0 (
    echo 增量编译失败！
    exit /b 1
)
set END_TIME=%TIME%
echo 增量编译完成: %START_TIME% - %END_TIME%
echo.

echo [3/3] ArchUnit架构测试
echo -----------------------------------
.\mvnw.cmd -pl flowengine-archtest test -DskipTests=false
if %ERRORLEVEL% neq 0 (
    echo 架构测试失败！
    exit /b 1
)
set END_TIME=%TIME%
echo 架构测试完成: %START_TIME% - %END_TIME%
echo.

echo ========================================
echo 性能监控完成
echo ========================================
echo 总时间: %START_TIME% - %END_TIME%
echo.

pause