param([string]$Request)
$ErrorActionPreference='Stop';$app=$null;$doc=$null;$owns=$false;$utf8=New-Object Text.UTF8Encoding($false)
[Console]::InputEncoding=$utf8;[Console]::OutputEncoding=$utf8
try { Add-Type -AssemblyName System.Web.Extensions } catch { [Console]::Error.WriteLine('BOOTSTRAP System.Web.Extensions / .NET initialization failed: '+$_.Exception.Message);exit 2 }
$json=New-Object System.Web.Script.Serialization.JavaScriptSerializer
function Reply($value){[Console]::WriteLine($json.Serialize($value));[Console]::Out.Flush()}
function Trace-Stage($stage){[IO.File]::AppendAllText(([IO.Path]::Combine([IO.Path]::GetDirectoryName($Request),'diagnostic.log')),([DateTime]::Now.ToString('s')+' '+$stage+[Environment]::NewLine),$utf8)}
function Close-OfficeDocument {
 if($doc -eq $null){return}
 if($ext -eq '.pptx'){$doc.Saved=-1;$doc.Close()}
 elseif($ext -eq '.docx'){$saveChanges=[object]0;$originalFormat=[object][Type]::Missing;$routeDocument=[object][Type]::Missing;$doc.Close([ref]$saveChanges,[ref]$originalFormat,[ref]$routeDocument)}
 else{$doc.Close($false)}
}
function New-OfficeApplication($name){
 $names=@($name,($name+'.14'));if($name -eq 'Word.Application'){$names+=@('KWPS.Application','WPS.Application')}elseif($name -eq 'Excel.Application'){$names+=@('KET.Application','ET.Application')}else{$names+=@('KWPP.Application','WPP.Application')}
 if($spec.ContainsKey('engine') -and $spec['engine'] -eq 'office32'){$names=@(($name+'.14'),$name)}
 if($spec.ContainsKey('engine') -and $spec['engine'] -eq 'wps'){$names=@($names | Where-Object {$_ -ne $name -and $_ -ne ($name+'.14')})}
 $errors=@();foreach($candidate in $names){try{Trace-Stage ('Creating COM '+$candidate);$instance=New-Object -ComObject $candidate;$pointer=[Runtime.InteropServices.Marshal]::GetIUnknownForObject($instance);try{$result=[Runtime.InteropServices.Marshal]::GetUniqueObjectForIUnknown($pointer)}finally{[void][Runtime.InteropServices.Marshal]::Release($pointer)};Trace-Stage ('COM ready '+$candidate);return $result}catch{$errors+=($candidate+': '+$_.Exception.Message)}};throw ($errors -join '; ')
}

try {
 Trace-Stage ('Bootstrap PowerShell='+$PSVersionTable.PSVersion.ToString()+'; bits='+([IntPtr]::Size*8)+'; CLR='+[Environment]::Version.ToString()+'; file='+$Request)
 $spec=$json.DeserializeObject([IO.File]::ReadAllText($Request,$utf8));$file=[string]$spec['file'];$ext=[IO.Path]::GetExtension($file).ToLower()
 if($ext -eq '.docx'){$app=New-OfficeApplication 'Word.Application';$owns=($app.Documents.Count -eq 0);if(!$owns){throw 'Word already has documents open; close them or use external editing'};try{Trace-Stage ('Application identity name='+$app.Name+'; version='+$app.Version+'; path='+$app.Path)}catch{};Trace-Stage 'Setting macro security';$app.AutomationSecurity=3;Trace-Stage 'Opening document';$app.Visible=$true;$doc=$app.Documents.Open($file);$pointer=[Runtime.InteropServices.Marshal]::GetIUnknownForObject($doc);try{$doc=[Runtime.InteropServices.Marshal]::GetUniqueObjectForIUnknown($pointer)}finally{[void][Runtime.InteropServices.Marshal]::Release($pointer)};$hwnd=0;try{$hwnd=[long]$doc.ActiveWindow.Hwnd}catch{}}
 elseif($ext -eq '.xlsx'){$app=New-OfficeApplication 'Excel.Application';$owns=($app.Workbooks.Count -eq 0);if(!$owns){throw 'Excel already has workbooks open; close them or use external editing'};try{Trace-Stage ('Application identity name='+$app.Name+'; version='+$app.Version+'; path='+$app.Path)}catch{};Trace-Stage 'Setting macro security';$app.AutomationSecurity=3;Trace-Stage 'Opening document';$app.EnableEvents=$false;$app.Visible=$true;$doc=$app.Workbooks.Open($file,0,$false);$hwnd=[long]$app.Hwnd}
 elseif($ext -eq '.pptx'){$app=New-OfficeApplication 'PowerPoint.Application';$owns=($app.Presentations.Count -eq 0);if(!$owns){throw 'PowerPoint already has presentations open; close them or use external editing'};try{Trace-Stage ('Application identity name='+$app.Name+'; version='+$app.Version+'; path='+$app.Path)}catch{};Trace-Stage 'Setting macro security';$app.AutomationSecurity=3;Trace-Stage 'Opening document';$app.Visible=-1;$doc=$app.Presentations.Open($file,0,0,-1);$hwnd=[long]$app.HWND}
 else{throw 'Unsupported Office format'}
 if($hwnd -eq 0){try{$hwnd=[long]$app.ActiveWindow.Hwnd}catch{}}
 if($hwnd -eq 0){try{$hwnd=[long]$doc.Windows.Item(1).Hwnd}catch{}}
 if($hwnd -eq 0){
  $processName=@('WINWORD','wps');if($ext -eq '.xlsx'){$processName=@('EXCEL','et','wps')}elseif($ext -eq '.pptx'){$processName=@('POWERPNT','wpp','wps')}
  if($spec.ContainsKey('engine') -and $spec['engine'] -eq 'office32'){$processName=@('WINWORD');if($ext -eq '.xlsx'){$processName=@('EXCEL')}elseif($ext -eq '.pptx'){$processName=@('POWERPNT')}}
  for($attempt=0;$attempt -lt 30 -and $hwnd -eq 0;$attempt++){
   $windows=@(Get-Process $processName -ErrorAction SilentlyContinue | Where-Object {$_.MainWindowHandle -ne 0 -and $_.MainWindowTitle.Contains([IO.Path]::GetFileNameWithoutExtension($file))})
   if($windows.Count -eq 1){$hwnd=$windows[0].MainWindowHandle.ToInt64()}else{Start-Sleep -Milliseconds 100}
  }
 }
 if($hwnd -eq 0){Trace-Stage 'COM/MainWindowHandle not available; requesting native document-window discovery'}
 Trace-Stage ('Window ready '+$hwnd);Reply @{ok=$true;hwnd=$hwnd}
 while(($line=[Console]::ReadLine()) -ne $null){try{$command=$json.DeserializeObject($line);$action=[string]$command['action'];if($action -eq 'save' -or $action -eq 'save-close'){$doc.Save()};if($action -eq 'save-close' -or $action -eq 'close'){Close-OfficeDocument;$doc=$null;Reply @{ok=$true;closed=$true;id=$command['id']};break};Reply @{ok=$true;saved=$true;id=$command['id']}}catch{Reply @{ok=$false;error=$_.Exception.Message;id=$command['id']}}}
}catch{Trace-Stage ($_.Exception.ToString()+' '+$_.ScriptStackTrace);$errorText=$_.Exception.Message;try{$errorText+=' HRESULT=0x'+$_.Exception.HResult.ToString('X8')}catch{};Reply @{ok=$false;error=$errorText}}
finally{if(Test-Path -LiteralPath ([IO.Path]::Combine([IO.Path]::GetDirectoryName($Request),'detach.flag'))){$doc=$null;$app=$null;$owns=$false};if($doc -ne $null){try{Close-OfficeDocument}catch{};try{[void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($doc)}catch{}};if($app -ne $null){if($owns){try{$app.Quit()}catch{}};try{[void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($app)}catch{}}}
