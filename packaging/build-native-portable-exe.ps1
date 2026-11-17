param(
    [string]$Version = "1.10.5",
    [string]$PayloadDirectory = "dist",
    [switch]$IncludeOfficeRenderer
)

$ErrorActionPreference = "Stop"

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$payloadPath = Join-Path $root $PayloadDirectory
$releasePath = Join-Path $root "release"
$archiverPath = Join-Path $PSScriptRoot "7zip\7za.exe"
$resourceEditorPath = Join-Path $PSScriptRoot "7zip\rcedit-x64.exe"
$iconPath = Join-Path $PSScriptRoot "softwarelogo.ico"
$sourcePath = Join-Path $PSScriptRoot "native-launcher.c"
$zigPath = Join-Path $root "tmp\zig-windows-x86_64-0.13.0\zig.exe"
$outputPath = Join-Path $releasePath "DongAn-CodeWise-$Version-Win7-x64-portable.exe"
$shaPath = "$outputPath.sha256"

foreach ($requiredPath in @(
        (Join-Path $payloadPath "ai-coding-client.jar"),
        (Join-Path $payloadPath "jre8\bin\javaw.exe"),
        $archiverPath, $resourceEditorPath, $iconPath, $sourcePath, $zigPath)) {
    if (-not (Test-Path -LiteralPath $requiredPath)) {
        throw "Required portable build file not found: $requiredPath"
    }
}

New-Item -ItemType Directory -Path $releasePath -Force | Out-Null
$stagePath = Join-Path $env:TEMP ("AI-Coding-Native-" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $stagePath -Force | Out-Null

try {
    $archivePath = Join-Path $stagePath "payload.7z"
    $launcherPath = Join-Path $stagePath "AI-Coding-Client-Launcher.exe"
    Push-Location $payloadPath
    try {
        $archiveArgs = @('a','-t7z',$archivePath,'*','-r','-mx=1','-y')
        if (-not $IncludeOfficeRenderer) {
            $archiveArgs += '-xr!tools\libreoffice'
        }
        & $archiverPath @archiveArgs | Out-Host
        if ($LASTEXITCODE -ne 0) {
            throw "Portable payload archive creation failed."
        }
    } finally {
        Pop-Location
    }

    $windowsHeaders = Join-Path $root "tmp\zig-windows-x86_64-0.13.0\lib\libc\include\any-windows-any"
    & $zigPath cc -target x86_64-windows-gnu -nostdlib -fno-stack-protector -O2 `
            -isystem $windowsHeaders $sourcePath -o $launcherPath `
            '-Wl,/subsystem:windows' -lkernel32 -luser32
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $launcherPath)) {
        throw "Native portable launcher compilation failed."
    }
    & $resourceEditorPath $launcherPath --set-icon $iconPath `
            --set-file-version "$Version.0" `
            --set-product-version "$Version.0" `
            --set-version-string "FileDescription" "DongAn CodeWise" `
            --set-version-string "ProductName" "DongAn CodeWise" `
            --set-version-string "CompanyName" "Internal" `
            --set-version-string "OriginalFilename" "DongAn-CodeWise-$Version-Win7-x64-portable.exe"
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
    "DongAn CodeWise Win7 native portable EXE created: $outputPath"
    "SHA256: $hash"
} finally {
    if (Test-Path -LiteralPath $stagePath) {
        $resolvedStage = [System.IO.Path]::GetFullPath($stagePath)
        $expectedParent = [System.IO.Path]::GetFullPath($env:TEMP).TrimEnd('\')
        if ([System.IO.Path]::GetDirectoryName($resolvedStage) -ne $expectedParent -or
                [System.IO.Path]::GetFileName($resolvedStage) -notmatch '^AI-Coding-Native-[0-9a-f]{32}$') {
            throw "Refusing to clean an unexpected staging path: $resolvedStage"
        }
        Remove-Item -LiteralPath $resolvedStage -Recurse -Force
    }
}
