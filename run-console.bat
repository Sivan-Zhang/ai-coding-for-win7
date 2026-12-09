@echo off
setlocal
cd /d "%~dp0"

set "APP_JAR=ai-coding-client-1.11.7.jar"
set "JAR_PATH=target\%APP_JAR%"
if not exist "%JAR_PATH%" set "JAR_PATH=%APP_JAR%"

if not exist "%JAR_PATH%" (
  echo Cannot find %APP_JAR%.
  echo Run mvn clean package first, or use package-dist.bat to assemble dist.
  pause
  exit /b 1
)

if exist "jre8\bin\java.exe" (
  "jre8\bin\java.exe" -jar "%JAR_PATH%"
) else (
  if exist "portable-payload\jre8\bin\java.exe" (
    "portable-payload\jre8\bin\java.exe" -jar "%JAR_PATH%"
  ) else (
    java -jar "%JAR_PATH%"
  )
)

endlocal
