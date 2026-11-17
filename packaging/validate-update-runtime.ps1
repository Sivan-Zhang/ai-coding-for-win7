param([string]$Base,[string]$Log)
$ErrorActionPreference='Stop'
if(!$Log){$Log=Join-Path $env:TEMP 'CodeWise-update-runtime.log'}
$process=$null;$stdout=$null;$stderr=$null
function Write-CheckLog($text){[IO.File]::AppendAllText($Log,([DateTime]::Now.ToString('s')+' '+$text+[Environment]::NewLine))}
try {
 $root=[IO.Path]::GetFullPath($Base)
 $java=Join-Path $root 'jre8\bin\java.exe'
 if(!(Test-Path -LiteralPath $java) -or !(Test-Path -LiteralPath (Join-Path $root 'jre8\bin\javaw.exe'))){throw 'Bundled Java launcher is missing'}
 $info=New-Object Diagnostics.ProcessStartInfo
 $info.FileName=$java;$info.Arguments='-version';$info.UseShellExecute=$false;$info.CreateNoWindow=$true;$info.RedirectStandardOutput=$true;$info.RedirectStandardError=$true
 $process=New-Object Diagnostics.Process;$process.StartInfo=$info
 if(!$process.Start()){throw 'Java runtime did not start'}
 $nativeHandle=$process.Handle
 if(!$process.WaitForExit(30000)){try{$process.Kill()}catch{};throw 'Java runtime probe timed out'}
 $code=$process.ExitCode;$text=$process.StandardOutput.ReadToEnd()+$process.StandardError.ReadToEnd()
 if($code -ne 0){throw ('Java runtime probe failed, exit code '+$code+'; '+$text)}
 if($text -notmatch '(openjdk|java) version "1\.8\.'){throw ('Existing runtime is not Java 8; '+$text)}
 if($text -notmatch '(64-Bit|amd64|x86_64|64bit)'){throw ('Existing runtime is not 64-bit; '+$text)}
 Write-CheckLog ('PASS: reusable Java 8 x64 at '+$root+'; Python/user-library hashes are not compared with the build machine')
 exit 0
}catch{try{Write-CheckLog ('FAILED: '+$_.Exception.Message)}catch{};[Console]::Error.WriteLine($_.Exception.Message);exit 2}
finally{
 if($process){$process.Close()}
 if($stdout){Remove-Item -LiteralPath $stdout -Force -ErrorAction SilentlyContinue}
 if($stderr){Remove-Item -LiteralPath $stderr -Force -ErrorAction SilentlyContinue}
}