param(
    [int]$Port = 8000
)

$ErrorActionPreference = "Stop"

$listener = New-Object System.Net.HttpListener
$prefix = "http://127.0.0.1:$Port/v1/"
$listener.Prefixes.Add($prefix)
$listener.Start()

Write-Host "Mock OpenAI-compatible server listening at $prefix"
Write-Host "Press Ctrl+C to stop."

function Read-Body($request) {
    $reader = New-Object System.IO.StreamReader($request.InputStream, $request.ContentEncoding)
    try {
        return $reader.ReadToEnd()
    } finally {
        $reader.Close()
    }
}

function Write-Json($response, [int]$statusCode, [string]$json) {
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($json)
    $response.StatusCode = $statusCode
    $response.ContentType = "application/json; charset=utf-8"
    $response.ContentLength64 = $bytes.Length
    $response.OutputStream.Write($bytes, 0, $bytes.Length)
    $response.OutputStream.Close()
}

function Escape-Json([string]$value) {
    if ($null -eq $value) {
        return ""
    }
    return $value.Replace("\", "\\").Replace("""", "\""").Replace("`r", "\r").Replace("`n", "\n")
}

function Get-Message-Text($body) {
    try {
        $json = $body | ConvertFrom-Json
        $parts = @()
        foreach ($message in $json.messages) {
            if ($message.content) {
                $parts += [string]$message.content
            }
        }
        return ($parts -join "`n")
    } catch {
        return $body
    }
}

function Get-First-File($messageText) {
    $pathMatch = [regex]::Match($messageText, "path:\s*(?<path>[^\r\n]+)")
    $contentMatch = [regex]::Match($messageText, "content:\s*(?<content>[\s\S]*?)\r?\n=== FILE END ===")
    if (-not $pathMatch.Success) {
        return @{ path = "Demo.java"; content = "class Demo {}" }
    }

    $content = ""
    if ($contentMatch.Success) {
        $content = $contentMatch.Groups["content"].Value
    }
    return @{ path = $pathMatch.Groups["path"].Value.Trim(); content = $content }
}

while ($listener.IsListening) {
    $context = $listener.GetContext()
    try {
        $requestPath = $context.Request.Url.AbsolutePath
        if ($context.Request.HttpMethod -ne "POST" -or $requestPath -ne "/v1/chat/completions") {
            Write-Json $context.Response 404 '{"error":"not found"}'
            continue
        }

        $requestBody = Read-Body $context.Request
        $messageText = Get-Message-Text $requestBody
        $file = Get-First-File $messageText
        $newContent = $file.content
        if ($newContent.Trim().Length -eq 0) {
            $newContent = "class Demo {}"
        }
        $newContent = $newContent.TrimEnd() + "`n// mock ai change"

        $changeJson = "{""summary"":""Mock response: appended one comment line."",""changes"":[{""path"":""" +
                (Escape-Json $file.path) + """,""newContent"":""" + (Escape-Json $newContent) + """}]}"
        $outerJson = "{""choices"":[{""message"":{""content"":""" + (Escape-Json $changeJson) + """}}]}"

        Write-Json $context.Response 200 $outerJson
        Write-Host ("Handled request for " + $file.path)
    } catch {
        $message = Escape-Json $_.Exception.Message
        Write-Json $context.Response 500 "{""error"":""$message""}"
    }
}
