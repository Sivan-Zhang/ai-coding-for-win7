@echo off
setlocal
pushd "%~dp0"
if exist "runtime\node.exe" (
  "runtime\node.exe" "scripts\doctor.mjs"
) else (
  node "scripts\doctor.mjs"
)
pause
popd
