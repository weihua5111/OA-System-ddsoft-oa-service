@echo off
rem Windows equivalent of "make new-feature ARGS=..." (Makefile target: new-feature).
rem Usage: new-feature.cmd <args forwarded to new_feature.py>
rem Mirrors the Makefile guard: ARGS is required.
setlocal
if "%~1"=="" (
  echo ARGS is required
  exit /b 1
)
where py >nul 2>nul
if %ERRORLEVEL%==0 (
  py "%~dp0new_feature.py" %*
) else (
  python "%~dp0new_feature.py" %*
)
exit /b %ERRORLEVEL%
