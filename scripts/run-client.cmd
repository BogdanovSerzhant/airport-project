@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0.." || exit /b 1
call mvn -q compile dependency:build-classpath -Dmdep.outputFile=target\cp.txt
if errorlevel 1 exit /b 1
for /f "usebackq eol= delims=" %%A in ("target\cp.txt") do set "CP=%%A"
java -cp "target\classes;%CP%" airport.client.ClientMain %*
exit /b %errorlevel%
