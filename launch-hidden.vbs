Option Explicit

Dim shell, fso, basePath, jarPath, javaPath, command
Set shell = CreateObject("WScript.Shell")
Set fso = CreateObject("Scripting.FileSystemObject")

basePath = fso.GetParentFolderName(WScript.ScriptFullName)
jarPath = fso.BuildPath(basePath, "target\ai-coding-client-1.10.5.jar")
If Not fso.FileExists(jarPath) Then
    jarPath = fso.BuildPath(basePath, "ai-coding-client-1.10.5.jar")
End If

If Not fso.FileExists(jarPath) Then
    MsgBox "Client JAR was not found. Build the project or use the delivery package.", vbExclamation, "AI Coding Client"
    WScript.Quit 1
End If

javaPath = fso.BuildPath(basePath, "jre8\bin\javaw.exe")
If Not fso.FileExists(javaPath) Then
    javaPath = fso.BuildPath(basePath, "portable-payload\jre8\bin\javaw.exe")
End If
If Not fso.FileExists(javaPath) Then
    javaPath = "javaw.exe"
End If

command = Chr(34) & javaPath & Chr(34) & " -jar " & Chr(34) & jarPath & Chr(34)
shell.Run command, 0, False
