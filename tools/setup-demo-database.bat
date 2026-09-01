@echo off
setlocal
cd /d "%~dp0.."

set "APP_JAR=ai-coding-for-win7-1.1.3.jar"
set "JAR_PATH=%APP_JAR%"
if not exist "%JAR_PATH%" set "JAR_PATH=target\%APP_JAR%"

if not exist "%JAR_PATH%" (
  echo Cannot find %APP_JAR%.
  echo Run mvn package first.
  pause
  exit /b 1
)

if exist "jre8\bin\java.exe" (
  "jre8\bin\java.exe" -cp "%JAR_PATH%" com.company.aicoding.database.DemoDatabaseInitializer
) else (
  java -cp "%JAR_PATH%" com.company.aicoding.database.DemoDatabaseInitializer
)

pause
endlocal
