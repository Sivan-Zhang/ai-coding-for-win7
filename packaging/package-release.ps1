param(
    [string]$Version = "1.1.3",
    [switch]$SkipVerify
)

$ErrorActionPreference = "Stop"

$root = Resolve-Path (Join-Path $PSScriptRoot "..")
$dist = Join-Path $root "dist"
$release = Join-Path $root "release"
$zipName = "ai-coding-for-win7-$Version.zip"
$zipPath = Join-Path $release $zipName
$shaPath = "$zipPath.sha256"

Push-Location $root
try {
    if (-not $SkipVerify) {
        .\verify-release.bat
    }

    if (-not (Test-Path $dist)) {
        throw "dist not found: $dist"
    }

    if (-not (Test-Path $release)) {
        New-Item -ItemType Directory -Force -Path $release | Out-Null
    }

    if (Test-Path $zipPath) {
        Remove-Item -LiteralPath $zipPath -Force
    }
    if (Test-Path $shaPath) {
        Remove-Item -LiteralPath $shaPath -Force
    }

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::CreateFromDirectory($dist, $zipPath)

    $hash = Get-FileHash -Algorithm SHA256 -LiteralPath $zipPath
    ($hash.Hash.ToLowerInvariant() + "  " + $zipName) |
            Set-Content -LiteralPath $shaPath -Encoding ASCII

    @(
        "Windows 7 x64 delivery package",
        "Preferred single-file delivery: ai-coding-for-win7-$Version-Win7-x64-native.exe",
        "It includes Java 8 and uses a native 7-Zip SFX launcher, so it does not require a separate Java or .NET installation.",
        "Alternative folder delivery: $zipName",
        "Do not use the older Java 17 or .NET single-file packages on Windows 7."
    ) | Set-Content -LiteralPath (Join-Path $release "README-WIN7-DELIVERY.txt") -Encoding ASCII

    "Release package created: $zipPath"
    "SHA256: $($hash.Hash.ToLowerInvariant())"
} finally {
    Pop-Location
}
