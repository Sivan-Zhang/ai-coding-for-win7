@echo off
setlocal
cd /d "%~dp0"

set "APP_JAR=target\ai-coding-for-win7-1.1.3.jar"
if not exist "%APP_JAR%" (
  echo Cannot find %APP_JAR%.
  echo Run mvn clean package first.
  pause
  exit /b 1
)

where java >nul 2>&1
if errorlevel 1 (
  echo Java 8 was not found in PATH.
  echo Install a JDK 8 runtime, reopen this window, and run this file again.
  pause
  exit /b 1
)

java -jar "%APP_JAR%"
if errorlevel 1 pause
endlocal
