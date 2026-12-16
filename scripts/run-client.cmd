@echo off
chcp 65001 >nul
cd /d "%~dp0.." || exit /b 1
call mvn -q compile dependency:build-classpath -Dmdep.outputFile=target\cp.txt
if errorlevel 1 exit /b 1
set /p CP=<target\cp.txt
java -cp "target\classes;%CP%" airport.client.ClientMain %*
exit /b %errorlevel%
