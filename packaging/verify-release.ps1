param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"

$root = Resolve-Path (Join-Path $PSScriptRoot "..")
$dist = Join-Path $root "dist"

function Assert-Exists($path, $label) {
    if (-not (Test-Path $path)) {
        throw "$label not found: $path"
    }
}

Push-Location $root
try {
    if ($SkipBuild) {
        .\package-dist.bat -SkipBuild
    } else {
        .\package-dist.bat -BuildExe
    }

    Assert-Exists (Join-Path $dist "ai-coding-for-win7.exe") "exe"
    Assert-Exists (Join-Path $dist "ai-coding-for-win7-1.1.3.jar") "jar"
    Assert-Exists (Join-Path $dist "config.properties") "config"
    Assert-Exists (Join-Path $dist "run.bat") "run script"
    Assert-Exists (Join-Path $dist "launch-hidden.vbs") "hidden launch script"
    Assert-Exists (Join-Path $dist "launch4j.xml") "Launch4j config"
    Assert-Exists (Join-Path $dist "README.md") "README"
    Assert-Exists (Join-Path $dist "ACCEPTANCE.md") "acceptance guide"
    Assert-Exists (Join-Path $dist "RELEASE_NOTES.md") "release notes"
    Assert-Exists (Join-Path $dist "logs") "logs directory"
    Assert-Exists (Join-Path $dist "jre8\bin\java.exe") "bundled Java 8 runtime"
    Assert-Exists (Join-Path $dist "RUNTIME.txt") "runtime descriptor"

    $exe = Join-Path $dist "ai-coding-for-win7.exe"
    $javaBefore = @(Get-CimInstance Win32_Process |
            Where-Object { $_.Name -in @("java.exe", "javaw.exe") } |
            Select-Object -ExpandProperty ProcessId)
    $process = Start-Process -FilePath $exe -PassThru -WindowStyle Hidden
    Start-Sleep -Seconds 3
    if ($process.HasExited -and $process.ExitCode -ne 0) {
        throw "exe launcher exited with code $($process.ExitCode)"
    }

    # Launch4j exits normally after it starts the embedded jar in javaw.exe.
    $escapedExe = [regex]::Escape([System.IO.Path]::GetFullPath($exe))
    $startedJava = @(Get-CimInstance Win32_Process |
            Where-Object {
                $_.Name -in @("java.exe", "javaw.exe") -and
                $javaBefore -notcontains $_.ProcessId -and
                $_.CommandLine -match $escapedExe
            })
    if ($startedJava.Count -eq 0) {
        throw "exe did not start a bundled Java application process"
    }
    foreach ($javaProcess in $startedJava) {
        Stop-Process -Id $javaProcess.ProcessId -Force
    }

    "Release verification passed."
    "Dist: $dist"
} finally {
    Pop-Location
}
