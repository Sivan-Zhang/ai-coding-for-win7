@echo off
setlocal
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "mock-vllm-server.ps1" %*
endlocal
