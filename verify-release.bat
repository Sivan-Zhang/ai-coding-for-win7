@echo off
setlocal
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "packaging\verify-release.ps1" %*
endlocal
