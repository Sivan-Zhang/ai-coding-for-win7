@echo off
setlocal
pushd "%~dp0"
if exist "runtime\node.exe" (
  "runtime\node.exe" "src\server.mjs"
) else (
  node "src\server.mjs"
)
if errorlevel 1 pause
popd
