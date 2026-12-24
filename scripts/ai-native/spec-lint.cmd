@echo off
rem 统一用 py 启动器：本机 python / python3 是 WindowsApps 占位程序，退出码 9009
setlocal
where py >nul 2>nul
if %ERRORLEVEL%==0 (
  py "%~dp0spec_lint.py" %*
) else (
  python "%~dp0spec_lint.py" %*
)
exit /b %ERRORLEVEL%
