@echo off
rem Windows equivalent of "make ai-native-tests" (Makefile target: ai-native-tests).
rem Use the py launcher: on this machine python/python3 are WindowsApps stubs (exit 9009).
setlocal
where py >nul 2>nul
if %ERRORLEVEL%==0 (
  py -m unittest discover -s "%~dp0tests" -p "test_*.py" -v
) else (
  python -m unittest discover -s "%~dp0tests" -p "test_*.py" -v
)
exit /b %ERRORLEVEL%
