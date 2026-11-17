param([string]$ClientDirectory)
$ErrorActionPreference='Continue'
$started=Get-Date
# PowerShell 2 on Win7 has no automatic PSScriptRoot.
if(!$PSScriptRoot){$scriptFolder=Split-Path -Parent $MyInvocation.MyCommand.Path}else{$scriptFolder=$PSScriptRoot}
$log=Join-Path $scriptFolder 'embedded-office-diagnostic.txt'
function Write-Diagnostic([string]$text){Write-Host $text;Add-Content -LiteralPath $log -Value $text -Encoding UTF8}
Set-Content -LiteralPath $log -Value 'CodeWise embedded Office diagnostic (no passwords or document contents)' -Encoding UTF8
Write-Diagnostic ('Time: '+$started.ToString('o'))
Write-Diagnostic ('OS: '+[Environment]::OSVersion.VersionString)
Write-Diagnostic ('Service pack: '+[Environment]::OSVersion.ServicePack)
Write-Diagnostic ('OS architecture: '+$env:PROCESSOR_ARCHITECTURE+' ; native architecture: '+$env:PROCESSOR_ARCHITEW6432)
Write-Diagnostic ('PowerShell: '+$PSVersionTable.PSVersion)
foreach($path in @('HKLM:\SOFTWARE\Microsoft\NET Framework Setup\NDP\v4\Full','HKLM:\SOFTWARE\WOW6432Node\Microsoft\NET Framework Setup\NDP\v4\Full')){
    $net=Get-ItemProperty -LiteralPath $path -ErrorAction SilentlyContinue
    if($net){Write-Diagnostic ('.NET at '+$path+' ; version='+$net.Version+' ; release='+$net.Release+' ; install='+$net.Install)}
}
$foundRuntime=$false
foreach($path in @('HKLM:\SOFTWARE\Microsoft\EdgeUpdate\Clients','HKLM:\SOFTWARE\WOW6432Node\Microsoft\EdgeUpdate\Clients','HKCU:\SOFTWARE\Microsoft\EdgeUpdate\Clients')){
    foreach($entry in @(Get-ChildItem -LiteralPath $path -ErrorAction SilentlyContinue)){
        $p=Get-ItemProperty -LiteralPath $entry.PSPath -ErrorAction SilentlyContinue
        if($p.name -match 'WebView2'){$foundRuntime=$true;Write-Diagnostic ('Runtime: '+$p.name+' ; version='+$p.pv+' ; registry='+$entry.Name)}
    }
}
if(!$foundRuntime){Write-Diagnostic 'No WebView2 Runtime registration found in the checked HKLM/HKCU registry views.'}
foreach($name in @('WEBVIEW2_BROWSER_EXECUTABLE_FOLDER','WEBVIEW2_USER_DATA_FOLDER','WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS')){
    $value=[Environment]::GetEnvironmentVariable($name)
    if($value){if($name -eq 'WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS'){Write-Diagnostic ($name+'=[set]')}else{Write-Diagnostic ($name+'='+$value)}}
}
if(!$ClientDirectory){$installed=Get-ItemProperty 'HKCU:\Software\CodeWise' -ErrorAction SilentlyContinue;$ClientDirectory=$installed.InstallDir}
if(!$ClientDirectory){$ClientDirectory=Join-Path $env:LOCALAPPDATA 'Programs\DongAnCodeWise'}
Write-Diagnostic ('Install directory: '+$ClientDirectory)
$versionFile=Join-Path $ClientDirectory 'active-version.txt'
if(Test-Path -LiteralPath $versionFile){
    $version=([IO.File]::ReadAllText($versionFile)).Trim()
    if($version -notmatch '^\d+\.\d+\.\d+$'){Write-Diagnostic 'ERROR: invalid active-version.txt';exit 1}
    $app=Join-Path $ClientDirectory ('versions\'+$version)
    Write-Diagnostic ('Client version: '+$version)
}else{$app=$ClientDirectory}
$web=Join-Path $app 'tools\webview'
$hostExe=Join-Path $web 'OfficeWebHost-v2.exe'
foreach($name in @('OfficeWebHost-v2.exe','Microsoft.Web.WebView2.Core.dll','Microsoft.Web.WebView2.WinForms.dll','WebView2Loader.dll')){
    $file=Join-Path $web $name
    if(Test-Path -LiteralPath $file){$info=Get-Item -LiteralPath $file;Write-Diagnostic ('File: '+$name+' ; bytes='+$info.Length+' ; version='+$info.VersionInfo.FileVersion)}else{Write-Diagnostic ('MISSING FILE: '+$file)}
}
$testUrl='http://192.168.67.1:12581/health'
try{
    $request=[Net.HttpWebRequest]::Create($testUrl);$request.Proxy=$null;$request.Timeout=5000
    $response=$request.GetResponse();Write-Diagnostic ('Gateway network check: '+[int]$response.StatusCode);$response.Close()
}catch{Write-Diagnostic ('Gateway network check ERROR: '+$_.Exception.Message)}
if(Test-Path -LiteralPath $hostExe){
    Write-Diagnostic 'Opening the SAME embedded-browser executable in standalone mode.'
    Write-Diagnostic 'If a browser window appears, note whether it shows {"ok":true}, then close that test window to finish.'
    $stdout=Join-Path $scriptFolder 'embedded-host-output.txt'
    $stderr=Join-Path $scriptFolder 'embedded-host-error.txt'
    try{
        $info=New-Object System.Diagnostics.ProcessStartInfo
        $info.FileName=$hostExe;$info.Arguments='"'+$testUrl+'"';$info.WorkingDirectory=$web
        $info.UseShellExecute=$false;$info.CreateNoWindow=$true;$info.RedirectStandardOutput=$true;$info.RedirectStandardError=$true
        $process=New-Object System.Diagnostics.Process
        $process.StartInfo=$info
        [void]$process.Start();$handle=$process.Handle
        $utf8=New-Object Text.UTF8Encoding
        $outReader=New-Object IO.StreamReader($process.StandardOutput.BaseStream,$utf8)
        $errReader=New-Object IO.StreamReader($process.StandardError.BaseStream,$utf8)
        $outText=$outReader.ReadToEnd();$errText=$errReader.ReadToEnd()
        $process.WaitForExit()
        [IO.File]::WriteAllText($stdout,$outText,$utf8);[IO.File]::WriteAllText($stderr,$errText,$utf8)
        Write-Diagnostic ('Host exit code: '+$process.ExitCode)
        if(Test-Path $stdout){Write-Diagnostic ('Host stdout: '+[IO.File]::ReadAllText($stdout))}
        if(Test-Path $stderr){Write-Diagnostic ('Host stderr: '+[IO.File]::ReadAllText($stderr))}
    }catch{Write-Diagnostic ('Host launch ERROR: '+$_.Exception.ToString())}
}
try{
    $events=Get-WinEvent -FilterHashtable @{LogName='Application';StartTime=$started} -ErrorAction SilentlyContinue | Where-Object {$_.Message -match 'OfficeWebHost|msedgewebview2'} | Select-Object -First 4
    foreach($event in $events){if($event){Write-Diagnostic ('Application event '+$event.Id+' ; '+$event.ProviderName+' ; '+$event.Message)}}
}catch{}
Write-Diagnostic ('Finished. Diagnostic file: '+$log)
Start-Process notepad.exe -ArgumentList ('"'+$log+'"')
