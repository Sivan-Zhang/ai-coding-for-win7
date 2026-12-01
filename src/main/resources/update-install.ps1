param([string]$Request,[switch]$NoPopup)
$ErrorActionPreference='Stop'
$utf8=New-Object Text.UTF8Encoding($false)
Add-Type -AssemblyName System.Web.Extensions
$json=New-Object System.Web.Script.Serialization.JavaScriptSerializer
$spec=$json.DeserializeObject([IO.File]::ReadAllText($Request,$utf8))
$target=[IO.Path]::GetFullPath([string]$spec['target']);$source=[IO.Path]::GetFullPath([string]$spec['source'])
$backup=$target+'.previous';$staged=$target+'.updating';$changed=$false
function Log($text){[IO.File]::AppendAllText([string]$spec['log'],([DateTime]::Now.ToString('s')+' '+$text+[Environment]::NewLine),$utf8)}
function Hash($path){$sha=[Security.Cryptography.SHA256]::Create();$stream=[IO.File]::OpenRead($path);try{return ([BitConverter]::ToString($sha.ComputeHash($stream))).Replace('-','').ToLower()}finally{$stream.Close();$sha.Clear()}}
try{
 Log 'Waiting for the original Java process to exit'
 for($i=0;$i -lt 180;$i++){if(!(Get-Process -Id ([int]$spec['pid']) -ErrorAction SilentlyContinue)){break};Start-Sleep -Seconds 1}
 if(Get-Process -Id ([int]$spec['pid']) -ErrorAction SilentlyContinue){throw 'Original application is still running; installation cancelled'}
 if(!(Test-Path -LiteralPath $target) -or [IO.Path]::GetExtension($target).ToLower() -ne '.exe' -or $source -eq $target){throw 'Invalid installation target'}
 if((Get-Item -LiteralPath $source).Length -ne [long]$spec['size'] -or (Hash $source) -ne [string]$spec['sha256']){throw 'Downloaded update hash/size mismatch'}
 if((Hash $target) -ne [string]$spec['originalSha256']){throw 'Original EXE changed after update was scheduled; refusing to overwrite'}
 Copy-Item -LiteralPath $source -Destination $staged -Force
 if((Hash $staged) -ne [string]$spec['sha256']){throw 'Staged update hash mismatch'}
 # Replace atomically on supported local filesystems; do not truncate the installed EXE.
 [IO.File]::Replace($staged,$target,$backup,$true);$changed=$true
 $start=New-Object Diagnostics.ProcessStartInfo
 $start.FileName=$target;$start.WorkingDirectory=[IO.Path]::GetDirectoryName($target);$start.UseShellExecute=$false;$start.CreateNoWindow=$true
 $start.EnvironmentVariables['CODEWISE_UPDATE_READY']=[string]$spec['ready']
 [void][Diagnostics.Process]::Start($start)
 Log 'New launcher started; waiting up to 240 seconds for UI readiness'
 for($i=0;$i -lt 240;$i++){if(Test-Path -LiteralPath ([string]$spec['ready'])){if(([IO.File]::ReadAllText([string]$spec['ready'])).Trim() -eq [string]$spec['build']){Log 'SUCCESS: new application confirmed ready';if(!$NoPopup){try{$popup=New-Object -ComObject WScript.Shell;[void]$popup.Popup('东安智码更新成功，已启动新版。',8,'东安智码更新',64)}catch{}};exit 0}};Start-Sleep -Seconds 1}
 throw 'New UI startup was not confirmed; restored previous EXE for next launch. No running user process will be terminated.'
}catch{
 Log ('FAILED: '+$_.Exception.Message)
 if($changed -and (Test-Path -LiteralPath $backup)){try{if((Hash $target) -ne [string]$spec['sha256']){throw 'Target changed externally; backup kept without overwriting it'};[IO.File]::Copy($backup,$target,$true);Log 'Previous EXE restored; reopen the application manually'}catch{Log ('Rollback failed; previous EXE remains at '+$backup)}}
 if(!$NoPopup){try{$popup=New-Object -ComObject WScript.Shell;[void]$popup.Popup(('Update did not complete. Reopen the application. Previous version: '+$backup+' Log: '+[string]$spec['log']),0,'CodeWise update',48)}catch{}}
 exit 1
}
