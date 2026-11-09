param([string]$Request,[string]$Result)
$ErrorActionPreference='Stop'
$app=$null; $document=$null; $quit=$false
$utf8=New-Object System.Text.UTF8Encoding($false)
try { Add-Type -AssemblyName System.Web.Extensions } catch { [Console]::Error.WriteLine('BOOTSTRAP System.Web.Extensions / .NET initialization failed: '+$_.Exception.Message);exit 2 }
$json=New-Object System.Web.Script.Serialization.JavaScriptSerializer
$json.MaxJsonLength=20971520
function New-OfficeApplication($name){
 $names=@($name,($name+'.14'));if($name -eq 'Word.Application'){$names+=@('KWPS.Application','WPS.Application')}elseif($name -eq 'Excel.Application'){$names+=@('KET.Application','ET.Application')}else{$names+=@('KWPP.Application','WPP.Application')}
 if($spec.ContainsKey('engine') -and $spec['engine'] -eq 'wps'){$names=@($names | Where-Object {$_ -ne $name -and $_ -ne ($name+'.14')})}
 $errors=@();foreach($candidate in $names){try{$instance=New-Object -ComObject $candidate;$pointer=[Runtime.InteropServices.Marshal]::GetIUnknownForObject($instance);try{return [Runtime.InteropServices.Marshal]::GetUniqueObjectForIUnknown($pointer)}finally{[void][Runtime.InteropServices.Marshal]::Release($pointer)}}catch{$errors+=($candidate+': '+$_.Exception.Message)}};throw ($errors -join '; ')
}

try {
 $spec=$json.DeserializeObject([IO.File]::ReadAllText($Request,$utf8)); $op=[string]$spec['op']
 if($op -eq 'environment') {
  $available=@{};$servers=@{};foreach($name in @('Word.Application','Excel.Application','PowerPoint.Application')){$available[$name]=$false;$key=[Microsoft.Win32.Registry]::ClassesRoot.OpenSubKey($name+'\CLSID');if($key -eq $null){$key=[Microsoft.Win32.Registry]::ClassesRoot.OpenSubKey('Wow6432Node\'+$name+'\CLSID')};if($key -ne $null){$id=[string]$key.GetValue('');$key.Close();if($id -ne ''){$server=[Microsoft.Win32.Registry]::ClassesRoot.OpenSubKey('CLSID\'+$id+'\LocalServer32');if($server -eq $null){$server=[Microsoft.Win32.Registry]::ClassesRoot.OpenSubKey('Wow6432Node\CLSID\'+$id+'\LocalServer32')};if($server -ne $null){$value=[string]$server.GetValue('');$server.Close();$available[$name]=($value -ne '');$servers[$name]=$value}}}}
  foreach($name in @('Word.Application','Excel.Application','PowerPoint.Application')){$legacy=[Microsoft.Win32.Registry]::ClassesRoot.OpenSubKey($name+'.14\CLSID');if($legacy -ne $null){$legacy.Close();$available[$name]=$true;$available[$name+'.14']=$true}}
  foreach($pair in @(@('Word.Application','KWPS.Application','WPS.Application'),@('Excel.Application','KET.Application','ET.Application'),@('PowerPoint.Application','KWPP.Application','WPP.Application'))){foreach($name in $pair){$key=[Microsoft.Win32.Registry]::ClassesRoot.OpenSubKey($name+'\CLSID');if($key -ne $null){$key.Close();$available[$pair[0]]=$true;$available[$name]=$true}}}
  $response=@{ok=$true;registered=$available;servers=$servers;powershell=$PSVersionTable.PSVersion.ToString();processBits=([IntPtr]::Size*8);clr=[Environment]::Version.ToString();executionPolicy=[string](Get-ExecutionPolicy);windows=[Environment]::OSVersion.VersionString;note='Registry probe only; real opening/rendering must still succeed.'}
 } else {
  $file=[string]$spec['file'];$output=[string]$spec['output'];$ext=[IO.Path]::GetExtension($file).ToLower();$readonly=($op -eq 'inspect' -or $op -eq 'render');$items=New-Object Collections.ArrayList
  if($ext -eq '.pptx' -or $ext -eq '.potx') {
   $app=New-OfficeApplication 'PowerPoint.Application';$quit=($app.Presentations.Count -eq 0);if(!$quit){throw 'PowerPoint already has open documents; use Java or close them first'};try{$app.AutomationSecurity=3}catch{}
   $readOnlyFlag=0;if($readonly){$readOnlyFlag=-1};$document=$app.Presentations.Open($file,$readOnlyFlag,0,0);$totalPages=$document.Slides.Count
   if($op -eq 'create' -and $spec.ContainsKey('slides')){$count=$document.Slides.Count;foreach($index in $spec['slides']){if([int]$index -lt 0 -or [int]$index -ge $count){throw 'Template slide index out of range'};$copy=$document.Slides.Item([int]$index+1).Duplicate();$copy.MoveTo($document.Slides.Count)};for($i=0;$i -lt $count;$i++){$document.Slides.Item(1).Delete()}}
   if($op -eq 'inspect'){for($i=1;$i -le $document.Slides.Count -and $i -le 40;$i++){$s=$document.Slides.Item($i);for($j=1;$j -le $s.Shapes.Count;$j++){$shape=$s.Shapes.Item($j);if($shape.HasTextFrame -ne 0){[void]$items.Add(@{slide=($i-1);shape=($j-1);name=$shape.Name;text=$shape.TextFrame.TextRange.Text})}}}}
   if($op -eq 'edit'){foreach($operation in $spec['operations']){$s=$document.Slides.Item([int]$operation['slide']+1);$shape=$s.Shapes.Item([int]$operation['shape']+1);if($operation['op'] -eq 'replaceText'){$shape.TextFrame.TextRange.Text=[string]$operation['text']}elseif($operation['op'] -eq 'replaceImage'){$left=$shape.Left;$top=$shape.Top;$width=$shape.Width;$height=$shape.Height;[void]$s.Shapes.AddPicture([string]$operation['path'],0,-1,$left,$top,$width,$height);$shape.Delete()}elseif($operation['op'] -eq 'tableCell'){$shape.Table.Cell([int]$operation['row']+1,[int]$operation['column']+1).Shape.TextFrame.TextRange.Text=[string]$operation['text']}else{throw 'Unsupported PowerPoint COM operation'}}}
   if($op -eq 'render'){$folder=[string]$spec['folder'];[IO.Directory]::CreateDirectory($folder)|Out-Null;$start=[int]$spec['start'];$end=[Math]::Min([int]$spec['end'],$document.Slides.Count-1);for($i=$start;$i -le $end;$i++){$image=[IO.Path]::Combine($folder,('page-'+($i+1)+'.png'));$imageHeight=[int][Math]::Round(1440*$document.PageSetup.SlideHeight/$document.PageSetup.SlideWidth);$document.Slides.Item($i+1).Export($image,'PNG',1440,$imageHeight);[void]$items.Add($image)}}
   if($op -eq 'edit' -or $op -eq 'create'){$document.SaveAs($output,24)}
  } elseif($ext -eq '.docx' -or $ext -eq '.dotx') {
   $app=New-OfficeApplication 'Word.Application';$quit=($app.Documents.Count -eq 0);if(!$quit){throw 'Word already has open documents; use Java or close them first'};$app.Visible=$false;try{$app.AutomationSecurity=3}catch{};$document=$app.Documents.Open($file,$false,$readonly,$false)
   if($op -eq 'inspect'){for($i=1;$i -le $document.Paragraphs.Count -and $i -le 200;$i++){[void]$items.Add(@{paragraph=($i-1);text=$document.Paragraphs.Item($i).Range.Text})};foreach($b in $document.Bookmarks){[void]$items.Add(@{bookmark=$b.Name;text=$b.Range.Text})};foreach($c in $document.ContentControls){[void]$items.Add(@{tag=$c.Tag;title=$c.Title;text=$c.Range.Text})}}
   if($op -eq 'edit'){foreach($operation in $spec['operations']){if($operation['op'] -eq 'replaceParagraph'){$range=$document.Paragraphs.Item([int]$operation['index']+1).Range;$tail=1;if($range.Text.EndsWith([string][char]13+[string][char]7)){$tail=2};$range.End=$range.End-$tail;$range.Text=[string]$operation['text']}elseif($operation['op'] -eq 'bookmark'){$name=[string]$operation['name'];if(!$document.Bookmarks.Exists($name)){throw ('Bookmark missing: '+$name)};$range=$document.Bookmarks.Item($name).Range;$range.Text=[string]$operation['text'];[void]$document.Bookmarks.Add($name,$range)}elseif($operation['op'] -eq 'contentControl'){$controls=$document.SelectContentControlsByTag([string]$operation['tag']);if($controls.Count -eq 0){throw 'Content control tag missing'};foreach($c in $controls){$c.Range.Text=[string]$operation['text']}}else{throw 'Unsupported Word COM operation'}}}
   if($op -eq 'render'){$pdf=[IO.Path]::Combine([string]$spec['folder'],'document.pdf');$document.ExportAsFixedFormat($pdf,17);[void]$items.Add($pdf)}
   if($op -eq 'edit' -or $op -eq 'create'){try{$document.SaveAs2($output,12)}catch{$document.SaveAs($output,12)}}
  } elseif($ext -eq '.xlsx' -or $ext -eq '.xltx') {
   $app=New-OfficeApplication 'Excel.Application';$quit=($app.Workbooks.Count -eq 0);if(!$quit){throw 'Excel already has open workbooks; use Java or close them first'};$app.Visible=$false;$app.DisplayAlerts=$false;$app.EnableEvents=$false;try{$app.AutomationSecurity=3}catch{};$document=$app.Workbooks.Open($file,0,$readonly)
   if($op -eq 'inspect'){foreach($sheet in $document.Worksheets){[void]$items.Add(@{sheet=$sheet.Name;usedRange=$sheet.UsedRange.Address()})}}
   if($op -eq 'edit'){foreach($operation in $spec['operations']){if($operation['op'] -ne 'cells'){throw 'Unsupported Excel COM operation'};$sheet=$document.Worksheets.Item([string]$operation['sheet']);$origin=$sheet.Range([string]$operation['start']);$r=0;foreach($row in $operation['rows']){$c=0;foreach($value in $row){$cell=$sheet.Cells.Item($origin.Row+$r,$origin.Column+$c);if($value -is [string] -and $value.StartsWith('=')){$cell.Formula=$value}else{$cell.Value2=$value};$c++};$r++}};$app.CalculateFull()}
   if($op -eq 'render'){$pdf=[IO.Path]::Combine([string]$spec['folder'],'workbook.pdf');$document.ExportAsFixedFormat(0,$pdf);[void]$items.Add($pdf)}
   if($op -eq 'edit' -or $op -eq 'create'){$document.SaveAs($output,51)}
  } else {throw 'Unsupported Office file extension'}
  $response=@{ok=$true;op=$op;engine='Microsoft Office COM';totalPages=$totalPages;items=$items.ToArray()}
 }
} catch {$response=@{ok=$false;error=$_.Exception.Message}}
finally {if($document -ne $null){try{if($app -ne $null -and $app.GetType().Name -ne ''){if($file -match '\.(pptx|potx)$'){$document.Saved=-1;$document.Close()}else{$document.Close($false)}}}catch{};try{[void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($document)}catch{}};if($app -ne $null){if($quit){try{$app.Quit()}catch{}};try{[void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($app)}catch{}}}
[IO.File]::WriteAllText($Result,$json.Serialize($response),$utf8)
