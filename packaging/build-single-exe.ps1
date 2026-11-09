param(
    [string]$Version = "1.1.3",
    [string]$PayloadDirectory = "dist"
)

$ErrorActionPreference = "Stop"

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$payloadPath = Join-Path $root $PayloadDirectory
$releasePath = Join-Path $root "release"
$archiverPath = Join-Path $PSScriptRoot "7zip\7za.exe"
$sfxModulePath = Join-Path $PSScriptRoot "7zip\7zS2.sfx"
$resourceEditorPath = Join-Path $PSScriptRoot "7zip\rcedit-x64.exe"
$iconPath = Join-Path $PSScriptRoot "softwarelogo.ico"
$configPath = Join-Path $PSScriptRoot "win7-sfx-config.txt"
$outputPath = Join-Path $releasePath "DongAn-CodeWise-$Version-Win7-x64-native.exe"
$shaPath = "$outputPath.sha256"

if (-not (Test-Path -LiteralPath (Join-Path $payloadPath "ai-coding-client.exe"))) {
    throw "Win7 application payload not found: $payloadPath. Run package-dist.bat -BuildExe first."
}
if (-not (Test-Path -LiteralPath (Join-Path $payloadPath "jre8\bin\java.exe"))) {
    throw "Bundled Java 8 runtime is missing from payload: $payloadPath\\jre8\\bin\\java.exe"
}
$runtimeRelease = Join-Path $payloadPath "jre8\release"
if (-not (Test-Path -LiteralPath $runtimeRelease) -or
        (Get-Content -LiteralPath $runtimeRelease -Raw) -notmatch 'JAVA_VERSION="1\.8\.') {
    throw "Payload does not contain a Java 8 runtime: $runtimeRelease"
}
foreach ($requiredPath in @($archiverPath, $sfxModulePath, $resourceEditorPath, $iconPath, $configPath)) {
    if (-not (Test-Path -LiteralPath $requiredPath)) {
        throw "Required native SFX packaging file not found: $requiredPath"
    }
}

New-Item -ItemType Directory -Path $releasePath -Force | Out-Null
$stagePath = Join-Path $env:TEMP ("AI-Coding-Win7-SFX-" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $stagePath -Force | Out-Null

try {
    $archivePath = Join-Path $stagePath "payload.7z"
    $styledSfxPath = Join-Path $stagePath "DongAn-CodeWise-SFX.exe"
    Copy-Item -LiteralPath $sfxModulePath -Destination $styledSfxPath -Force
    & $resourceEditorPath $styledSfxPath --set-icon $iconPath
    if ($LASTEXITCODE -ne 0) {
        throw "Could not apply the application icon to the native SFX module."
    }
    & $resourceEditorPath $styledSfxPath --set-file-version "$Version.0" `
            --set-product-version "$Version.0" `
            --set-version-string "FileDescription" "DongAn CodeWise" `
            --set-version-string "ProductName" "DongAn CodeWise" `
            --set-version-string "CompanyName" "Internal" `
            --set-version-string "OriginalFilename" "DongAn-CodeWise-$Version-Win7-x64-native.exe"
    if ($LASTEXITCODE -ne 0) {
        throw "Could not apply product metadata to the native launcher."
    }

    Push-Location $payloadPath
    try {
        # Keep memory usage modest so the release build is reliable on developer machines.
        & $archiverPath a -t7z $archivePath "*" -r -mx=1 -y | Out-Host
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $archivePath)) {
            throw "Native archive creation failed."
        }
    } finally {
        Pop-Location
    }

    if (Test-Path -LiteralPath $outputPath) {
        Remove-Item -LiteralPath $outputPath -Force
    }
    $copyCommand = 'copy /b "{0}"+"{1}"+"{2}" "{3}"' -f $styledSfxPath, $configPath, $archivePath, $outputPath
    & cmd.exe /c $copyCommand | Out-Host
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $outputPath)) {
        throw "Native SFX assembly failed."
    }

    $hash = (Get-FileHash -LiteralPath $outputPath -Algorithm SHA256).Hash.ToLowerInvariant()
    ($hash + "  " + [System.IO.Path]::GetFileName($outputPath)) |
            Set-Content -LiteralPath $shaPath -Encoding ASCII
    $sizeMb = [math]::Round((Get-Item -LiteralPath $outputPath).Length / 1MB, 1)
    "Win7 native standalone EXE created: $outputPath"
    "Size: $sizeMb MB"
    "SHA256: $hash"
} finally {
    if (Test-Path -LiteralPath $stagePath) {
        Remove-Item -LiteralPath $stagePath -Recurse -Force
    }
}
