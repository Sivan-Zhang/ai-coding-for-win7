param([string]$Request,[switch]$NoPopup)
$ErrorActionPreference='Stop'
$utf8=New-Object Text.UTF8Encoding($false)
Add-Type -AssemblyName System.Web.Extensions
$json=New-Object System.Web.Script.Serialization.JavaScriptSerializer
$spec=$json.DeserializeObject([IO.File]::ReadAllText($Request,$utf8))
$target=[IO.Path]::GetFullPath([string]$spec['target']);$source=[IO.Path]::GetFullPath([string]$spec['source'])
$root=[IO.Path]::GetDirectoryName($target);$pointer=Join-Path $root 'active-version.txt'
$oldVersion=$null;$installedVersion=$null;$changed=$false;$updateLock=$null
function Log($text){[IO.File]::AppendAllText([string]$spec['log'],([DateTime]::Now.ToString('s')+' '+$text+[Environment]::NewLine),$utf8)}
function Hash($path){$sha=[Security.Cryptography.SHA256]::Create();$stream=[IO.File]::OpenRead($path);try{return ([BitConverter]::ToString($sha.ComputeHash($stream))).Replace('-','').ToLower()}finally{$stream.Close();$sha.Clear()}}
try{
 $name=[IO.Path]::GetFileName($target)
 $currentName='Dongyao-Lingxi.exe'
 $legacyName='DongAn-CodeWise.exe'
 if($name -ne $currentName -and $name -ne $legacyName){throw ('Unsupported launcher: '+$name)}
 if(!(Test-Path -LiteralPath $target -PathType Leaf)){throw ('Missing launcher: '+$target)}
 if(!(Test-Path -LiteralPath $pointer -PathType Leaf)){throw ('Missing active-version.txt in '+$root)}
 Log ('Updating '+$name+' to build '+$spec['build'])
 try{
  $updateLock=[IO.File]::Open((Join-Path $root 'update-install.lock'),[IO.FileMode]::OpenOrCreate,[IO.FileAccess]::ReadWrite,[IO.FileShare]::None)
 }catch{
  $lockError=$_.Exception
  while($lockError.InnerException){$lockError=$lockError.InnerException}
  $code=[Runtime.InteropServices.Marshal]::GetHRForException($lockError) -band 65535
  if($code -eq 32 -or $code -eq 33){Log 'SKIPPED: another installed update is running';exit 0}
  throw
 }
 $oldVersion=[IO.File]::ReadAllText($pointer).Trim();if($oldVersion -notmatch '^\d+\.\d+\.\d+(\.\d+)?$'){throw 'Invalid active version'}
 $parts=$oldVersion.Split('.')
 if($parts.Length -eq 4 -and [long]$parts[3] -ge [long]$spec['build'] -and
    (Test-Path -LiteralPath (Join-Path $root ('versions/'+$oldVersion+'/ai-coding-client.jar')) -PathType Leaf)){
  Log ('SKIPPED: active build already current: '+$oldVersion)
  exit 0
 }
 if((Get-Item -LiteralPath $source).Length -ne [long]$spec['size'] -or (Hash $source) -ne [string]$spec['sha256']){throw 'Installer hash/size mismatch'}
 for($i=0;$i -lt 180;$i++){if(!(Get-Process -Id ([int]$spec['pid']) -ErrorAction SilentlyContinue)){break};Start-Sleep -Seconds 1}
 if(Get-Process -Id ([int]$spec['pid']) -ErrorAction SilentlyContinue){throw 'Original application still running'}
 if((Hash $target) -ne [string]$spec['originalSha256']){throw 'Installed launcher changed since update scheduling'}
 Copy-Item -LiteralPath $target -Destination ($target+'.previous') -Force
 $installInfo=New-Object Diagnostics.ProcessStartInfo
 $installInfo.FileName=$source;$installInfo.Arguments='/UPDATEFLOW /D='+$root
 $installInfo.UseShellExecute=$false;$installInfo.CreateNoWindow=$false
 $install=New-Object Diagnostics.Process
 $install.StartInfo=$installInfo
 try{if(!$install.Start()){throw 'Installer did not start'};$handle=$install.Handle;$changed=$true;$install.WaitForExit();$installCode=$install.ExitCode}finally{$install.Close()}
 $installedVersion=[IO.File]::ReadAllText($pointer).Trim()
 if($installCode -eq 1 -and $installedVersion -eq $oldVersion){Log 'CANCELLED: installer closed by user';exit 0}
 if($installCode -ne 0){throw ('Installer failed; exit code '+$installCode)}
 if($installedVersion -notmatch '^\d+\.\d+\.\d+\.\d+$'){throw 'Invalid installed version'}
 $installedParts=$installedVersion.Split('.')
 if($installedParts.Length -ne 4 -or [long]$installedParts[3] -ne [long]$spec['build']){throw 'Installer did not activate the requested build'}
 $start=New-Object Diagnostics.ProcessStartInfo
 $nextLauncher=Join-Path $root $currentName
 if(!(Test-Path -LiteralPath $nextLauncher -PathType Leaf)){throw 'Installed Lingxi launcher missing'}
 if(!(Test-Path -LiteralPath (Join-Path $root ('versions/'+$installedVersion+'/ai-coding-client.jar')) -PathType Leaf)){throw 'Installed client JAR missing'}
 $start.FileName=$nextLauncher;$start.WorkingDirectory=$root;$start.UseShellExecute=$false;$start.CreateNoWindow=$true
 $start.EnvironmentVariables['CODEWISE_UPDATE_READY']=[string]$spec['ready']
 [void][Diagnostics.Process]::Start($start)
 for($i=0;$i -lt 240;$i++){if(Test-Path -LiteralPath ([string]$spec['ready'])){if(([IO.File]::ReadAllText([string]$spec['ready'])).Trim() -eq [string]$spec['build']){Log 'SUCCESS: installed application ready';if(!$NoPopup){try{$w=New-Object -ComObject WScript.Shell;[void]$w.Popup('灵犀更新成功，已启动新版。',8,'灵犀更新',64)}catch{}};exit 0}};Start-Sleep -Seconds 1}
 throw 'Startup not confirmed; previous version restored for next launch'
}catch{
 $failure=$_.Exception.Message
 Log ('FAILED: '+$failure)
 if($changed -and $oldVersion -and (!(Test-Path -LiteralPath $pointer) -or ($installedVersion -and [IO.File]::ReadAllText($pointer).Trim() -eq $installedVersion))){[IO.File]::WriteAllText($pointer,$oldVersion,$utf8);if(Test-Path -LiteralPath ($target+'.previous')){Copy-Item -LiteralPath ($target+'.previous') -Destination $target -Force}}
 if(!$NoPopup){
  try{
   $w=New-Object -ComObject WScript.Shell
   $message="灵犀自动更新未完成。"+[Environment]::NewLine+$failure+[Environment]::NewLine+"详细日志："+[string]$spec['log']
   if((Test-Path -LiteralPath $source -PathType Leaf) -and (Hash $source) -eq [string]$spec['sha256']){
    $answer=$w.Popup(($message+[Environment]::NewLine+"是否打开已校验的安装包所在目录？请先退出灵犀，再双击安装包。"+[Environment]::NewLine+$source),0,'灵犀更新',52)
    if($answer -eq 6){[void][Diagnostics.Process]::Start((Join-Path $env:WINDIR 'explorer.exe'),('/select,"'+$source+'"'))}
   }else{[void]$w.Popup($message,0,'灵犀更新',48)}
  }catch{Log ('Notification failed: '+$_.Exception.Message)}
 }
 exit 1
}finally{
 if($updateLock){$updateLock.Close()}
}
