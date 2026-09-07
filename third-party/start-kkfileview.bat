@echo off
REM Start kkFileView service
REM Development date: 2026-09-07
REM Author: chenweihua

set SCRIPT_DIR=%~dp0
cd /d "%SCRIPT_DIR%"
echo Current directory: %CD%
echo Starting kkFileView service...

REM Check if jar exists
if not exist "lib\kkFileView-5.0.2.jar" (
    echo ERROR: lib\kkFileView-5.0.2.jar not found
    echo Please build kkFileView first: cd ..\kkfileview\server ^&^& mvn -q -DskipTests package
    echo Then copy kkfileview\server\target\kkFileView-5.0.2.jar to third-party\lib\
    exit /b 1
)

REM Check if port 8012 is already in use
netstat -ano | findstr ":8012" >nul
if %errorlevel% equ 0 (
    echo WARNING: Port 8012 is already in use, kkFileView may be running
    echo To restart, please run stop-kkfileview.bat first
    exit /b 1
)

REM Start kkFileView
echo Starting: java -jar lib\kkFileView-5.0.2.jar
start "kkFileView" java -jar "%SCRIPT_DIR%lib\kkFileView-5.0.2.jar"
echo kkFileView service startup command executed

REM Wait and check if service started successfully
echo Waiting for kkFileView service to start...
timeout /t 10 /nobreak >nul

REM Check if port 8012 is listening
netstat -ano | findstr ":8012" >nul
if %errorlevel% equ 0 (
    echo kkFileView service started successfully, port 8012 is listening
) else (
    echo WARNING: kkFileView service may have failed to start, please check logs
)
