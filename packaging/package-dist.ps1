param(
    [switch]$SkipBuild,
    [switch]$BuildExe,
    [string]$BuildDirectory = "target"
)

$ErrorActionPreference = "Stop"

$root = Resolve-Path (Join-Path $PSScriptRoot "..")
$dist = Join-Path $root "dist"
$targetJar = Join-Path $root (Join-Path $BuildDirectory "ai-coding-for-win7-1.1.3.jar")
$targetExe = Join-Path $root (Join-Path $BuildDirectory "ai-coding-for-win7.exe")
$distJar = Join-Path $dist "ai-coding-for-win7-1.1.3.jar"
$portableJar = Join-Path $dist "ai-coding-for-win7.jar"
$distExe = Join-Path $dist "ai-coding-for-win7.exe"
$logs = Join-Path $dist "logs"
$bundledJre = Join-Path $root "jre8"
$bundledJava = Join-Path $bundledJre "bin\java.exe"

if (-not $SkipBuild) {
    Push-Location $root
    try {
        if ($BuildExe) {
            mvn -Pexe clean verify
        } else {
            mvn clean package
        }
    } finally {
        Pop-Location
    }
}

if (-not (Test-Path $targetJar)) {
    throw "Jar not found: $targetJar"
}

if (-not (Test-Path $bundledJava)) {
    throw "Missing bundled Win7 x64 JRE 8: $bundledJava. Place a complete JRE 8 runtime in the project jre8 folder before packaging."
}

$javaVersionProcessInfo = New-Object System.Diagnostics.ProcessStartInfo
$javaVersionProcessInfo.FileName = $bundledJava
$javaVersionProcessInfo.Arguments = "-version"
$javaVersionProcessInfo.UseShellExecute = $false
$javaVersionProcessInfo.RedirectStandardOutput = $true
$javaVersionProcessInfo.RedirectStandardError = $true
$javaVersionProcess = New-Object System.Diagnostics.Process
$javaVersionProcess.StartInfo = $javaVersionProcessInfo
[void]$javaVersionProcess.Start()
$javaVersion = $javaVersionProcess.StandardOutput.ReadToEnd() + $javaVersionProcess.StandardError.ReadToEnd()
$javaVersionProcess.WaitForExit()
if ($javaVersionProcess.ExitCode -ne 0) {
    throw "Unable to run bundled Java runtime: $javaVersion"
}
if ($javaVersion -notmatch '(?m)(java|openjdk) version "1\.8\.') {
    throw "Bundled runtime is not Java 8: $javaVersion"
}

$resolvedRoot = [System.IO.Path]::GetFullPath($root)
$resolvedDist = [System.IO.Path]::GetFullPath($dist)
if (-not $resolvedDist.StartsWith($resolvedRoot, [System.StringComparison]::OrdinalIgnoreCase)) {
    throw "Refusing to write outside project root: $resolvedDist"
}

if (Test-Path $dist) {
    Remove-Item -LiteralPath $dist -Recurse -Force
}

New-Item -ItemType Directory -Force -Path $dist | Out-Null
New-Item -ItemType Directory -Force -Path $logs | Out-Null

Copy-Item -LiteralPath $targetJar -Destination $distJar
Copy-Item -LiteralPath $targetJar -Destination $portableJar
if (Test-Path $targetExe) {
    Copy-Item -LiteralPath $targetExe -Destination $distExe
}
if (Test-Path -LiteralPath (Join-Path $root "config.properties")) {
    Copy-Item -LiteralPath (Join-Path $root "config.properties") -Destination (Join-Path $dist "config.properties")
} else {
    Copy-Item -LiteralPath (Join-Path $root "config.example.properties") -Destination (Join-Path $dist "config.properties")
}
Copy-Item -LiteralPath (Join-Path $root "run.bat") -Destination (Join-Path $dist "run.bat")
Copy-Item -LiteralPath (Join-Path $root "launch-hidden.vbs") -Destination (Join-Path $dist "launch-hidden.vbs")
Copy-Item -LiteralPath (Join-Path $root "run-console.bat") -Destination (Join-Path $dist "run-console.bat")
Copy-Item -LiteralPath (Join-Path $PSScriptRoot "launch4j.xml") -Destination (Join-Path $dist "launch4j.xml")
Copy-Item -LiteralPath (Join-Path $root "README.md") -Destination (Join-Path $dist "README.md")
Copy-Item -LiteralPath (Join-Path $root "ACCEPTANCE.md") -Destination (Join-Path $dist "ACCEPTANCE.md")
Copy-Item -LiteralPath (Join-Path $root "RELEASE_NOTES.md") -Destination (Join-Path $dist "RELEASE_NOTES.md")

if (Test-Path (Join-Path $root "tools\tesseract")) {
    New-Item -ItemType Directory -Force -Path (Join-Path $dist "tools") | Out-Null
    Copy-Item -LiteralPath (Join-Path $root "tools\tesseract") `
            -Destination (Join-Path $dist "tools\tesseract") -Recurse
}

Copy-Item -LiteralPath $bundledJre -Destination (Join-Path $dist "jre8") -Recurse

@(
    "Bundled runtime: Java 8 x64",
    "Launch path: jre8\\bin\\java.exe",
    "Runtime version:",
    $javaVersion.Trim()
) | Set-Content -LiteralPath (Join-Path $dist "RUNTIME.txt") -Encoding ASCII

"Dist assembled at $dist"
