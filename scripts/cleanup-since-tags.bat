@echo off
chcp 65001 >nul
echo 开始清理@since标签...

REM 清理@since JDK 25标签
echo 清理@since JDK 25标签...
findstr /S /I "@since JDK 25" *.java > temp_jdk25.txt
for /f "delims=" %%f in (temp_jdk25.txt) do (
    powershell -Command "(Get-Content '%%f') -replace '@since JDK 25', '' | Set-Content '%%f'"
)

REM 清理@since 2026-09-04标签  
echo 清理@since 2026-09-04标签...
findstr /S /I "@since 2026-09-04" *.java > temp_20260904.txt
for /f "delims=" %%f in (temp_20260904.txt) do (
    powershell -Command "(Get-Content '%%f') -replace '@since 2026-09-04', '' | Set-Content '%%f'"
)

REM 清理临时文件
del temp_jdk25.txt
del temp_20260904.txt

echo 清理完成！
echo 验证清理结果...
findstr /S /I "@since JDK 25" *.java
findstr /S /I "@since 2026-09-04" *.java

echo 如果上面没有输出，说明清理成功！
pause