param([string]$Fixture)
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../tmp/update-installer-smoke'))
New-Item -ItemType Directory -Path $root -Force | Out-Null
$run=Join-Path $root ([Guid]::NewGuid().ToString());New-Item -ItemType Directory -Path $run | Out-Null
$utf8=New-Object Text.UTF8Encoding($false)
function Hash($p){return (Get-FileHash -LiteralPath $p -Algorithm SHA256).Hash.ToLower()}
$installer=(Resolve-Path (Join-Path $PSScriptRoot '../../src/main/resources/update-install.ps1')).Path
$target=Join-Path $run 'client.exe';$source=Join-Path $run 'new.exe';$request=Join-Path $run 'request.json'
$spec=@{target=$target;source=$source;pid=2147483646;build=12345;ready=(Join-Path $run 'ready.txt');log=(Join-Path $run 'install.log')}
function RunInstaller {
 $spec.size=(Get-Item -LiteralPath $source).Length;$spec.sha256=Hash $source;$spec.originalSha256=Hash $target
 [IO.File]::WriteAllText($request,($spec|ConvertTo-Json),$utf8)
 & "$env:WINDIR/System32/WindowsPowerShell/v1.0/powershell.exe" -NoProfile -NonInteractive -ExecutionPolicy Bypass -File $installer -Request $request -NoPopup
 return $LASTEXITCODE
}
[IO.File]::WriteAllBytes($target,[byte[]](1,2,3,4));$old=Hash $target
[IO.File]::WriteAllBytes($source,[byte[]](77,90,0,0))
if((RunInstaller) -ne 1 -or (Hash $target) -ne $old){throw 'Failed launcher was not rolled back'}
Copy-Item -LiteralPath $Fixture -Destination $source -Force
if((RunInstaller) -ne 0 -or (Hash $target) -ne (Hash $source)){throw 'Ready fixture was not installed'}
if((Hash ($target+'.previous')) -ne $old){throw 'Previous version backup missing'}
$spec.originalSha256='0'*64;[IO.File]::WriteAllText($request,($spec|ConvertTo-Json),$utf8);$before=Hash $target
& "$env:WINDIR/System32/WindowsPowerShell/v1.0/powershell.exe" -NoProfile -NonInteractive -ExecutionPolicy Bypass -File $installer -Request $request -NoPopup
if($LASTEXITCODE -ne 1 -or (Hash $target) -ne $before){throw 'Externally changed target was overwritten'}
Write-Output 'PASS: actual EXE replacement, launch readiness, rollback and changed-target protection'
