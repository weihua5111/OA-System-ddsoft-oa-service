@echo off
rem ============================================
rem  Fast incremental build with mvnd (parallel)
rem  Builds flowengine-server and its dependency closure
rem  Usage: build-fast [extra maven args]
rem  Requires: JDK 25, JAVA_HOME set
rem ============================================
setlocal
set "MVND_HOME=%~dp0maven-mvnd-1.0.6-windows-amd64"
cd /d "%~dp0.."
"%MVND_HOME%\bin\mvnd.cmd" -T 1C -pl flowengine-server -am install -DskipTests %*
endlocal
