@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Check-EmbeddedOffice.ps1" %*
echo.
echo Please send embedded-office-diagnostic.txt after the test window is closed.
pause
