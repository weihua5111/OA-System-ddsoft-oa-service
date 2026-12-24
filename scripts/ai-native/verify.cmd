@echo off
rem Use the py launcher: on this machine python/python3 are WindowsApps stubs (exit 9009).
rem Usage: verify.cmd TASK_ID [extra args are forwarded to verify.py]
setlocal enabledelayedexpansion
set "SCRIPT_DIR=%~dp0"
if "%~1"=="" (
  echo Usage: verify.cmd TASK_ID [extra verify.py args]
  exit /b 1
)
set "TASK=%~1"
shift
set "ARGS="
:collect
if "%~1"=="" goto run
set "ARGS=!ARGS! %1"
shift
goto collect
:run
where py >nul 2>nul
if %ERRORLEVEL%==0 (
  py "!SCRIPT_DIR!verify.py" --task %TASK% !ARGS!
) else (
  python "!SCRIPT_DIR!verify.py" --task %TASK% !ARGS!
)
exit /b %ERRORLEVEL%
