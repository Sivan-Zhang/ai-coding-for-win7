# Windows 7 x64 portable EXE

The portable build produces one self-extracting EXE. It includes the application JAR and a Java 8 runtime, so the recipient does not need a separate Java installation.

## Prerequisites

These files are deliberately not committed to the public repository:

- A redistributable Windows x64 Java 8 runtime in `jre8\\`.
- Zig 0.13 or compatible at `tools\\zig\\zig.exe`, or an explicit path passed with `-ZigPath`.
- `7za.exe` and `rcedit-x64.exe` in `packaging\\7zip\\`.

## Build

```bat
mvn clean package
package-dist.bat -SkipBuild
powershell -ExecutionPolicy Bypass -File packaging\\build-native-portable-exe.ps1 -Version 1.8.1 -ZigPath C:\\tools\\zig\\zig.exe
```

Output:

```text
release\\ai-coding-for-win7-1.8.1-Win7-x64-portable.exe
release\\ai-coding-for-win7-1.8.1-Win7-x64-portable.exe.sha256
```

## Verification

Before publishing, run the EXE on a clean Windows 7 x64 test environment. Verify that it starts, can open a project, and reports a missing model configuration clearly instead of failing silently.
