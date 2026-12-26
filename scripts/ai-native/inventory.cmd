@echo off
rem Windows equivalent of "make inventory" (Makefile target: inventory).
rem Use the py launcher: on this machine python/python3 are WindowsApps stubs (exit 9009).
setlocal
where py >nul 2>nul
if %ERRORLEVEL%==0 (
  py "%~dp0inventory.py" %*
) else (
  python "%~dp0inventory.py" %*
)
exit /b %ERRORLEVEL%
