@echo off
REM Build kkFileView and copy to third-party directory
REM Development date: 2026-09-07
REM Author: chenweihua

cd /d "%~dp0"
echo Current directory: %CD%
echo Building kkFileView...

REM Enter kkfileview/server directory
cd kkfileview\server

REM Execute Maven package
echo Executing Maven package command...
call mvn -q -DskipTests package

if %errorlevel% neq 0 (
    echo ERROR: Maven package failed
    exit /b 1
)

REM Check if jar was created
if not exist "target\kkFileView-5.0.2.jar" (
    echo ERROR: JAR file not created
    exit /b 1
)

REM Create third-party directory
cd ..\..
if not exist "third-party" mkdir third-party

REM Copy jar to third-party directory
echo Copying JAR to third-party directory...
copy /Y "kkfileview\server\target\kkFileView-5.0.2.jar" "third-party\kkFileView-5.0.2.jar"

if %errorlevel% equ 0 (
    echo Build completed: third-party\kkFileView-5.0.2.jar
) else (
    echo ERROR: Failed to copy JAR
    exit /b 1
)

echo Done
