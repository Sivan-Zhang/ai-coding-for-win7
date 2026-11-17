param([string]$Version='1.10.5',[string]$PayloadDirectory='portable-payload',[switch]$UpdateOnly,[string]$OutputDirectory='release')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$zig=Join-Path $root 'tmp\zig-windows-x86_64-0.13.0\zig.exe'
$nsis=Join-Path $root 'tmp\installer-tools\nsis\nsis-3.11\makensis.exe'
$launcher=Join-Path $root 'tmp\installed-launcher.exe'
$releaseOutput=Join-Path $root $OutputDirectory
New-Item -ItemType Directory -Force $releaseOutput|Out-Null
$output=Join-Path $releaseOutput "DongAn-CodeWise-$Version-Win7-x64-Setup.exe"
if($UpdateOnly){$output=Join-Path $releaseOutput "DongAn-CodeWise-$Version-Win7-x64-Update.exe"}
if($Version -notmatch '^\d+\.\d+\.\d+$'){throw 'Invalid version'}
& $zig cc -target x86_64-windows-gnu -Os -fno-stack-protector -nostdlib -isystem (Join-Path $root 'tmp\zig-windows-x86_64-0.13.0\lib\libc\include\any-windows-any') '-Wl,/subsystem:windows' (Join-Path $PSScriptRoot 'installed-launcher.c') -lkernel32 -luser32 -o $launcher
if($LASTEXITCODE){throw 'Launcher build failed'}
& (Join-Path $PSScriptRoot '7zip\rcedit-x64.exe') $launcher --set-icon (Join-Path $PSScriptRoot 'softwarelogo.ico') --set-file-version "$Version.0" --set-product-version "$Version.0"
if($LASTEXITCODE){throw 'Launcher metadata failed'}
$payload=Join-Path $root $PayloadDirectory
$buildNumber=((Get-Content -LiteralPath (Join-Path $root 'src/main/resources/release.properties') | Where-Object {$_ -match '^build='}) -replace '^build=','').Trim()
if($buildNumber -notmatch '^\d+$'){throw 'Release build number missing'}
$argsList=@('/INPUTCHARSET','UTF8',"/DVERSION=$Version","/DBUILD=$buildNumber","/DPAYLOAD=$payload","/DLAUNCHER=$launcher","/DOUTPUT=$output")
if($UpdateOnly){$argsList+='/DUPDATE_ONLY'}
& $nsis @argsList (Join-Path $PSScriptRoot 'installer.nsi')
if($LASTEXITCODE){throw 'Installer build failed'}
(Get-FileHash $output -Algorithm SHA256).Hash.ToLower() | Set-Content "$output.sha256"
Write-Output $output
