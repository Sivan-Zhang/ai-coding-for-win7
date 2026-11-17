param([string]$SdkDirectory='tmp\installer-tools\webview')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$sdk=Join-Path $root $SdkDirectory
$target=Join-Path $root 'portable-payload\tools\webview'
New-Item -ItemType Directory -Force $target | Out-Null
foreach($name in @('Microsoft.Web.WebView2.Core.dll','Microsoft.Web.WebView2.WinForms.dll')){$source=Join-Path $sdk "lib\net45\$name";$dest=Join-Path $target $name;if(!(Test-Path $dest) -or (Get-FileHash $source).Hash -ne (Get-FileHash $dest).Hash){Copy-Item $source $dest -Force}}
$source=Join-Path $sdk 'runtimes\win-x64\native\WebView2Loader.dll';$dest=Join-Path $target 'WebView2Loader.dll';if(!(Test-Path $dest) -or (Get-FileHash $source).Hash -ne (Get-FileHash $dest).Hash){Copy-Item $source $dest -Force}
& "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /target:exe /platform:x64 "/out:$target\OfficeWebHost-v2.exe" /reference:System.Windows.Forms.dll /reference:System.Drawing.dll "/reference:$target\Microsoft.Web.WebView2.Core.dll" "/reference:$target\Microsoft.Web.WebView2.WinForms.dll" (Join-Path $PSScriptRoot 'webview\OfficeWebHost.cs')
if($LASTEXITCODE){throw 'WebView host build failed; close running editor hosts before rebuilding'}
