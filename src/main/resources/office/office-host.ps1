param([string]$Request)
$ErrorActionPreference='Stop';$app=$null;$doc=$null;$owns=$false;$utf8=New-Object Text.UTF8Encoding($false)
[Console]::InputEncoding=$utf8;[Console]::OutputEncoding=$utf8
Add-Type -AssemblyName System.Web.Extensions
$json=New-Object System.Web.Script.Serialization.JavaScriptSerializer
function Reply($value){[Console]::WriteLine($json.Serialize($value));[Console]::Out.Flush()}
function New-OfficeApplication($name){
 $instance=New-Object -ComObject $name
 $pointer=[Runtime.InteropServices.Marshal]::GetIUnknownForObject($instance)
 try{return [Runtime.InteropServices.Marshal]::GetUniqueObjectForIUnknown($pointer)}finally{[void][Runtime.InteropServices.Marshal]::Release($pointer)}
}
try {
 $spec=$json.DeserializeObject([IO.File]::ReadAllText($Request,$utf8));$file=[string]$spec['file'];$ext=[IO.Path]::GetExtension($file).ToLower()
 if($ext -eq '.docx'){$app=New-OfficeApplication 'Word.Application';$owns=($app.Documents.Count -eq 0);if(!$owns){throw 'Word already has documents open; close them or use external editing'};$app.AutomationSecurity=3;$app.Visible=$true;$doc=$app.Documents.Open($file);$pointer=[Runtime.InteropServices.Marshal]::GetIUnknownForObject($doc);try{$doc=[Runtime.InteropServices.Marshal]::GetUniqueObjectForIUnknown($pointer)}finally{[void][Runtime.InteropServices.Marshal]::Release($pointer)};$hwnd=0;try{$hwnd=[long]$doc.ActiveWindow.Hwnd}catch{}}
 elseif($ext -eq '.xlsx'){$app=New-OfficeApplication 'Excel.Application';$owns=($app.Workbooks.Count -eq 0);if(!$owns){throw 'Excel already has workbooks open; close them or use external editing'};$app.AutomationSecurity=3;$app.EnableEvents=$false;$app.Visible=$true;$doc=$app.Workbooks.Open($file,0,$false);$hwnd=[long]$app.Hwnd}
 elseif($ext -eq '.pptx'){$app=New-OfficeApplication 'PowerPoint.Application';$owns=($app.Presentations.Count -eq 0);if(!$owns){throw 'PowerPoint already has presentations open; close them or use external editing'};$app.AutomationSecurity=3;$app.Visible=-1;$doc=$app.Presentations.Open($file,0,0,-1);$hwnd=[long]$app.HWND}
 else{throw 'Unsupported Office format'}
 if($hwnd -eq 0){
  $processName='WINWORD';if($ext -eq '.xlsx'){$processName='EXCEL'}elseif($ext -eq '.pptx'){$processName='POWERPNT'}
  for($attempt=0;$attempt -lt 30 -and $hwnd -eq 0;$attempt++){
   $windows=@(Get-Process $processName -ErrorAction SilentlyContinue | Where-Object {$_.MainWindowHandle -ne 0 -and $_.MainWindowTitle.Contains([IO.Path]::GetFileNameWithoutExtension($file))})
   if($windows.Count -eq 1){$hwnd=$windows[0].MainWindowHandle.ToInt64()}else{Start-Sleep -Milliseconds 100}
  }
 }
 if($hwnd -eq 0){throw 'Office did not expose a unique document window'}
 Reply @{ok=$true;hwnd=$hwnd}
 while(($line=[Console]::ReadLine()) -ne $null){try{$command=$json.DeserializeObject($line);$action=[string]$command['action'];if($action -eq 'save' -or $action -eq 'save-close'){$doc.Save()};if($action -eq 'save-close' -or $action -eq 'close'){if($ext -eq '.pptx'){$doc.Saved=-1;$doc.Close()}else{$doc.Close($false)};$doc=$null;Reply @{ok=$true;closed=$true};break};Reply @{ok=$true;saved=$true}}catch{Reply @{ok=$false;error=$_.Exception.Message}}}
}catch{Reply @{ok=$false;error=$_.Exception.Message}}
finally{if($doc -ne $null){try{if($ext -eq '.pptx'){$doc.Saved=-1;$doc.Close()}else{$doc.Close($false)}}catch{};try{[void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($doc)}catch{}};if($app -ne $null){if($owns){try{$app.Quit()}catch{}};try{[void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($app)}catch{}}}
