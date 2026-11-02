param(
    [string]$Version = "1.8.1",
    [string]$PayloadDirectory = "dist",
    [string]$ZigPath = ""
)

$ErrorActionPreference = "Stop"

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$payloadPath = Join-Path $root $PayloadDirectory
$releasePath = Join-Path $root "release"
$archiverPath = Join-Path $PSScriptRoot "7zip\7za.exe"
$resourceEditorPath = Join-Path $PSScriptRoot "7zip\rcedit-x64.exe"
$sourcePath = Join-Path $PSScriptRoot "native-launcher.c"
$zigPath = if ([string]::IsNullOrWhiteSpace($ZigPath)) {
    Join-Path $root "tools\zig\zig.exe"
} else {
    $ZigPath
}
$outputPath = Join-Path $releasePath "ai-coding-for-win7-$Version-Win7-x64-portable.exe"
$shaPath = "$outputPath.sha256"

foreach ($requiredPath in @(
        (Join-Path $payloadPath "ai-coding-for-win7.jar"),
        (Join-Path $payloadPath "jre8\bin\javaw.exe"),
        $archiverPath, $resourceEditorPath, $sourcePath, $zigPath)) {
    if (-not (Test-Path -LiteralPath $requiredPath)) {
        throw "Required portable build file not found: $requiredPath"
    }
}

New-Item -ItemType Directory -Path $releasePath -Force | Out-Null
$stagePath = Join-Path $env:TEMP ("AI-Coding-Native-" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $stagePath -Force | Out-Null

try {
    $archivePath = Join-Path $stagePath "payload.7z"
    $launcherPath = Join-Path $stagePath "ai-coding-for-win7-launcher.exe"
    Push-Location $payloadPath
    try {
        & $archiverPath a -t7z $archivePath "*" -r -mx=1 -y | Out-Host
        if ($LASTEXITCODE -ne 0) {
            throw "Portable payload archive creation failed."
        }
    } finally {
        Pop-Location
    }

    $windowsHeaders = Join-Path (Split-Path -Parent $zigPath) "lib\libc\include\any-windows-any"
    & $zigPath cc -target x86_64-windows-gnu -nostdlib -fno-stack-protector -O2 `
            -isystem $windowsHeaders $sourcePath -o $launcherPath `
            '-Wl,/subsystem:windows' -lkernel32 -luser32
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $launcherPath)) {
        throw "Native portable launcher compilation failed."
    }
    & $resourceEditorPath $launcherPath --set-file-version "$Version.0" `
            --set-product-version "$Version.0" `
            --set-version-string "FileDescription" "AI Coding for Win7" `
            --set-version-string "ProductName" "AI Coding for Win7"
    if ($LASTEXITCODE -ne 0) {
        throw "Could not apply product metadata to the portable launcher."
    }

    $parts = @($launcherPath, $archiverPath, $archivePath)
    $output = [System.IO.File]::Open($outputPath, [System.IO.FileMode]::Create,
            [System.IO.FileAccess]::Write, [System.IO.FileShare]::None)
    try {
        foreach ($part in $parts) {
            $input = [System.IO.File]::OpenRead($part)
            try {
                $input.CopyTo($output)
            } finally {
                $input.Dispose()
            }
        }
        $writer = New-Object System.IO.BinaryWriter($output, [System.Text.Encoding]::ASCII, $true)
        try {
            $writer.Write([byte[]][char[]]"AICPAY1`0")
            $writer.Write([UInt64](Get-Item -LiteralPath $archiverPath).Length)
            $writer.Write([UInt64](Get-Item -LiteralPath $archivePath).Length)
        } finally {
            $writer.Dispose()
        }
    } finally {
        $output.Dispose()
    }

    $hash = (Get-FileHash -LiteralPath $outputPath -Algorithm SHA256).Hash.ToLowerInvariant()
    ($hash + "  " + [System.IO.Path]::GetFileName($outputPath)) |
            Set-Content -LiteralPath $shaPath -Encoding ASCII
    "AI Coding for Win7 native portable EXE created: $outputPath"
    "SHA256: $hash"
} finally {
    if (Test-Path -LiteralPath $stagePath) {
        Remove-Item -LiteralPath $stagePath -Recurse -Force
    }
}
