param([string]$Version='',[string]$PayloadDirectory='portable-payload',[switch]$UpdateOnly,[string]$OutputDirectory='release')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$meta=Get-Content -Raw -LiteralPath (Join-Path $root 'src/main/resources/release.properties') | ConvertFrom-StringData
if(!$Version){$Version=$meta.version}
if($Version -ne $meta.version){throw 'Installer version does not match release.properties'}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$jar=[IO.Compression.ZipFile]::OpenRead((Join-Path $root "$PayloadDirectory/ai-coding-client.jar"))
try{
 foreach($resource in 'release.properties','update-installed.ps1'){
  $entry=$jar.GetEntry($resource)
  if(!$entry){throw "Missing $resource in installer JAR"}
  $reader=New-Object IO.StreamReader($entry.Open())
  try{$actual=$reader.ReadToEnd()}finally{$reader.Dispose()}
  $expected=[IO.File]::ReadAllText((Join-Path $root "src/main/resources/$resource"))
  if($actual -cne $expected){throw "Stale $resource in installer JAR"}
 }
 $installer=[IO.File]::ReadAllText((Join-Path $PSScriptRoot 'installer.nsi'))
 if($installer -notmatch 'File /oname=([^\s]+\.exe) "\$\{LAUNCHER\}"'){throw 'Missing launcher in installer'}
 if(!$actual.Contains(('$currentName='+[char]39+$Matches[1]+[char]39))){throw 'Mismatch between installed launcher and updater'}
}finally{$jar.Dispose()}
$zig=Join-Path $root 'tmp\zig-windows-x86_64-0.13.0\zig.exe'
$nsis=Join-Path $root 'tmp\installer-tools\nsis\nsis-3.11\makensis.exe'
$launcher=Join-Path $root 'tmp\installed-launcher.exe'
$releaseOutput=Join-Path $root $OutputDirectory
New-Item -ItemType Directory -Force $releaseOutput|Out-Null
$output=Join-Path $releaseOutput "Dongyao-Lingxi-$Version-Win7-x64-Setup.exe"
if($UpdateOnly){$output=Join-Path $releaseOutput "Dongyao-Lingxi-$Version-Win7-x64-Update.exe"}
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
