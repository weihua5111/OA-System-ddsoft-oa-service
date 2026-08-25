@echo off
rem ============================================
rem  Full parallel clean build with mvnd
rem  Usage: build-all [extra maven args]
rem  Requires: JDK 25, JAVA_HOME set
rem ============================================
setlocal
set "MVND_HOME=%~dp0maven-mvnd-1.0.6-windows-amd64"
cd /d "%~dp0.."
"%MVND_HOME%\bin\mvnd.cmd" -T 1C clean install -DskipTests %*
endlocal
