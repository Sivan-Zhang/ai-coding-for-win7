param([long]$WindowHandle, [string]$OutputFile)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName UIAutomationClient
Add-Type -AssemblyName UIAutomationTypes

$window = [System.Windows.Automation.AutomationElement]::FromHandle([IntPtr]$WindowHandle)
$typeProperty = [System.Windows.Automation.AutomationElement]::ControlTypeProperty
$documentType = [System.Windows.Automation.ControlType]::Document
$isDocument = New-Object System.Windows.Automation.PropertyCondition($typeProperty, $documentType)
$page = $null
for ($attempt = 0; $attempt -lt 5 -and !$page; $attempt++) {
    $documents = $window.FindAll([System.Windows.Automation.TreeScope]::Descendants, $isDocument)
    foreach ($candidate in $documents) {
        if (!$candidate.Current.IsOffscreen -and !$candidate.Current.BoundingRectangle.IsEmpty) {
            $page = $candidate
            break
        }
    }
    if (!$page) { Start-Sleep -Milliseconds 200 }
}
if (!$page) { exit 3 }

$walker = [System.Windows.Automation.TreeWalker]::ControlViewWalker
$text = New-Object System.Text.StringBuilder
$limit = 56000
$script:count = 0
$script:truncated = $false
$excluded = @('Edit', 'Button', 'ComboBox', 'Menu', 'MenuBar', 'MenuItem', 'ToolBar', 'CheckBox', 'RadioButton', 'Slider')

function Add-Line([string]$line) {
    if ($null -eq $line -or $line.Trim().Length -eq 0) { return }
    $remaining = $limit - $text.Length - 1
    if ($remaining -le 0) { $script:truncated = $true; return }
    $line = $line.Trim()
    if ($line.Length -gt $remaining) {
        $line = $line.Substring(0, $remaining)
        if ([char]::IsHighSurrogate($line[$line.Length - 1])) { $line = $line.Substring(0, $line.Length - 1) }
        $script:truncated = $true
    }
    [void]$text.Append($line).Append([char]10)
}

function Read-Node($node, [int]$depth) {
    if ($depth -gt 48 -or $script:count -ge 4500 -or $text.Length -ge $limit) {
        $script:truncated = $true
        return
    }
    $script:count++
    $current = $node.Current
    $type = $current.ControlType.ProgrammaticName -replace '^ControlType\.', ''
    if ($current.IsPassword -or $excluded -contains $type) { return }
    if ($type -eq 'Text') {
        Add-Line $current.Name
        return
    }
    $child = $walker.GetFirstChild($node)
    if (!$child -and $type -eq 'Hyperlink') { Add-Line $current.Name }
    while ($child -and $script:count -lt 4500 -and $text.Length -lt $limit) {
        Read-Node $child ($depth + 1)
        $child = $walker.GetNextSibling($child)
    }
    if ($child) { $script:truncated = $true }
}

Read-Node $page 0
if ($text.Length -eq 0) { exit 4 }
$title = $page.Current.Name
if (!$title -or !$title.Trim()) { $title = $window.Current.Name }
$title = $title -replace '[\r\n]', ' '
if ($title.Length -gt 160) { $title = $title.Substring(0, 160) }
$header = if ($script:truncated) { 'PARTIAL' } else { 'COMPLETE' }
[IO.File]::WriteAllText($OutputFile, "$header`n$title`n" + $text.ToString(), (New-Object System.Text.UTF8Encoding($false)))
