param([string]$Version = "1.6.0")
$ErrorActionPreference = "Stop"
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw 'Invalid version' }
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$jar = Join-Path $root "target/ai-coding-client-$Version.jar"
if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the desktop JAR first' }
$destination = Join-Path $root "release/CodeWise-Account-Server-$Version-linux"
New-Item -ItemType Directory -Path $destination -Force | Out-Null
Copy-Item -LiteralPath $jar -Destination (Join-Path $destination 'codewise-account-server.jar')
Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'account-server') -File | ForEach-Object { Copy-Item -LiteralPath $_.FullName -Destination $destination }
$archive = Join-Path $root "release/CodeWise-Account-Server-$Version-linux.zip"
Push-Location $destination
try { & (Join-Path $PSScriptRoot '7zip/7za.exe') a -tzip $archive '*' -mx=1 -y; if ($LASTEXITCODE -ne 0) { throw 'Archive failed' } } finally { Pop-Location }
Get-FileHash -LiteralPath $archive -Algorithm SHA256
