Unicode true
SetCompressor /SOLID lzma
!define PAYLOAD_VERSION "${VERSION}.${BUILD}"
!include "MUI2.nsh"
!include "FileFunc.nsh"
Var TestMode
Var UpdateFlow
Var OldVersion
Var WelcomeTitle
Var WelcomeText
Function .onInit
 ${GetParameters} $0
 ClearErrors
 ${GetOptions} $0 "/TEST" $1
 IfErrors +2
 StrCpy $TestMode "1"
 ClearErrors
 ${GetOptions} $0 "/UPDATEFLOW" $1
 IfErrors +2
 StrCpy $UpdateFlow "1"
 StrCpy $WelcomeTitle "安装东曜·灵犀"
 StrCpy $WelcomeText "安装程序将为你配置本机程序。项目、知识库和用户设置会保存在原来的位置。"
 ; Resolve previous installations in place.
 StrCmp $TestMode "1" readVersion
 IfFileExists "$INSTDIR\active-version.txt" readVersion
 ReadRegStr $1 HKCU "Software\CodeWise" "InstallDir"
 StrCmp $1 "" legacyDefault
 IfFileExists "$1\active-version.txt" useLegacy
 legacyDefault:
 StrCpy $1 "$LOCALAPPDATA\Programs\DongAnCodeWise"
 IfFileExists "$1\active-version.txt" 0 readVersion
 useLegacy:
 StrCpy $INSTDIR $1
 readVersion:
 IfFileExists "$INSTDIR\active-version.txt" 0 fresh
 FileOpen $0 "$INSTDIR\active-version.txt" r
 FileRead $0 $OldVersion
 FileClose $0
 StrLen $1 $OldVersion
 System::Call 'shlwapi::StrSpnW(w "$OldVersion", w "0123456789.") i.r2'
 StrCmp $1 $2 0 invalid
 StrCmp $1 0 invalid
 StrCpy $WelcomeTitle "更新东曜·灵犀"
 StrCpy $WelcomeText "将更新现有程序，保留项目、知识库和用户设置。无需重新选择安装位置。"
 !ifdef UPDATE_ONLY
  StrCmp $OldVersion "${PAYLOAD_VERSION}" 0 +4
  MessageBox MB_ICONINFORMATION "当前已是此版本，无需重复更新。"
  SetErrorLevel 0
  Quit
  InitPluginsDir
  SetOutPath "$PLUGINSDIR"
  File "validate-update-runtime.ps1"
  ExecWait '"$SYSDIR\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -NonInteractive -WindowStyle Hidden -ExecutionPolicy Bypass -File "$PLUGINSDIR\validate-update-runtime.ps1" -Base "$INSTDIR\versions\$OldVersion" -Log "$TEMP\DongyaoLingxi-update-runtime.log"' $0
  StrCmp $0 0 ready
  MessageBox MB_ICONSTOP "现有 Java 运行环境无法启动或版本不符。详细原因见：$TEMP\DongyaoLingxi-update-runtime.log。可用完整安装包修复。" /SD IDOK
  SetErrorLevel 2
  Abort
 !endif
 Goto ready
 fresh:
 !ifdef UPDATE_ONLY
  MessageBox MB_ICONSTOP "未找到已安装版本，请先运行完整安装包，或选择正确的更新目录。"
  SetErrorLevel 2
  Abort
 !endif
 Goto ready
 invalid:
 MessageBox MB_ICONSTOP "安装目录的版本记录无效，请使用完整安装包修复。"
 Abort
 ready:
FunctionEnd
Function FinishPre
 StrCmp $UpdateFlow "1" 0 +2
 Abort
FunctionEnd
Function DirectoryPre
 StrCmp $OldVersion "" +2
 Abort
FunctionEnd
!ifndef VERSION
!define VERSION "1.10.0"
!endif
!ifndef PAYLOAD
!error "PAYLOAD required"
!endif
!ifndef LAUNCHER
!error "LAUNCHER required"
!endif
!ifndef OUTPUT
!error "OUTPUT required"
!endif
Name "东曜·灵犀 ${VERSION}"
OutFile "${OUTPUT}"
InstallDir "$LOCALAPPDATA\Programs\DongyaoLingxi"
InstallDirRegKey HKCU "Software\DongyaoLingxi" "InstallDir"
RequestExecutionLevel user
!define MUI_ABORTWARNING
!define MUI_ICON "softwarelogo.ico"
!define MUI_FINISHPAGE_RUN "$INSTDIR\Dongyao-Lingxi.exe"
!define MUI_WELCOMEPAGE_TITLE "$WelcomeTitle"
!define MUI_WELCOMEPAGE_TEXT "$WelcomeText"
!insertmacro MUI_PAGE_WELCOME
!define MUI_PAGE_CUSTOMFUNCTION_PRE DirectoryPre
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!define MUI_PAGE_CUSTOMFUNCTION_PRE FinishPre
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "SimpChinese"
Section "智码"
 SetShellVarContext current
 ; Never overwrite a JAR that a running JVM may still be reading.
 IfFileExists "$INSTDIR\versions\${PAYLOAD_VERSION}\ai-coding-client.jar" 0 payloadUnlocked
 System::Call 'kernel32::CreateFileW(w "$INSTDIR\versions\${PAYLOAD_VERSION}\ai-coding-client.jar", i 0x40000000, i 0, p 0, i 3, i 0, p 0) p.r0'
 StrCmp $0 -1 payloadBusy
 System::Call 'kernel32::CloseHandle(p r0)'
 Goto payloadUnlocked
 payloadBusy:
 MessageBox MB_ICONSTOP "此版本正在运行或程序文件被占用。请先退出东曜·灵犀，再重新安装；未覆盖现有程序文件。" /SD IDOK
 SetErrorLevel 2
 Abort
 payloadUnlocked:
 SetOutPath "$INSTDIR\versions\${PAYLOAD_VERSION}"
 !ifdef UPDATE_ONLY
 File /r /x libreoffice /x jre8 /x python /x OfficeWebHost.exe /x OfficeWebHost-new.exe "${PAYLOAD}\*.*"
 CreateDirectory "$INSTDIR\versions\${PAYLOAD_VERSION}\jre8"
 CreateDirectory "$INSTDIR\versions\${PAYLOAD_VERSION}\tools\python"
 ClearErrors
 CopyFiles /SILENT "$INSTDIR\versions\$OldVersion\jre8\*.*" "$INSTDIR\versions\${PAYLOAD_VERSION}\jre8"
 IfErrors copyFailed
 IfFileExists "$INSTDIR\versions\$OldVersion\tools\python\*.*" 0 copied
 CopyFiles /SILENT "$INSTDIR\versions\$OldVersion\tools\python\*.*" "$INSTDIR\versions\${PAYLOAD_VERSION}\tools\python"
 IfErrors copyFailed
 Goto copied
 copyFailed:
 MessageBox MB_ICONSTOP "复用运行环境失败，原版本入口未更改。请检查磁盘空间并重试。"
 SetErrorLevel 2
 Abort
 copied:
 !else
 File /r /x libreoffice /x OfficeWebHost.exe /x OfficeWebHost-new.exe "${PAYLOAD}\*.*"
 !endif
 File /oname=Dongyao-Lingxi.ico "softwarelogo.ico"
 SetOutPath "$INSTDIR"
 File /oname=Dongyao-Lingxi.exe "${LAUNCHER}"
 FileOpen $0 "$INSTDIR\active-version.txt" w
 FileWrite $0 "${PAYLOAD_VERSION}"
 FileClose $0
 WriteUninstaller "$INSTDIR\Uninstall.exe"
 StrCmp $TestMode "1" done
 Delete "$DESKTOP\东安智码.lnk"
 Delete "$SMPROGRAMS\东安智码\东安智码.lnk"
 RMDir "$SMPROGRAMS\东安智码"
 Delete "$DESKTOP\灵犀.lnk"
 Delete "$SMPROGRAMS\灵犀\灵犀.lnk"
 RMDir "$SMPROGRAMS\灵犀"
 CreateDirectory "$SMPROGRAMS\东曜·灵犀"
 CreateShortcut "$SMPROGRAMS\东曜·灵犀\东曜·灵犀.lnk" "$INSTDIR\Dongyao-Lingxi.exe" "" "$INSTDIR\versions\${PAYLOAD_VERSION}\Dongyao-Lingxi.ico" 0
 CreateShortcut "$DESKTOP\东曜·灵犀.lnk" "$INSTDIR\Dongyao-Lingxi.exe" "" "$INSTDIR\versions\${PAYLOAD_VERSION}\Dongyao-Lingxi.ico" 0
 WriteRegStr HKCU "Software\DongyaoLingxi" "InstallDir" "$INSTDIR"
 ReadRegStr $1 HKCU "Software\CodeWise" "InstallDir"
 StrCmp $1 "$INSTDIR" 0 checkLegacyUninstall
 DeleteRegValue HKCU "Software\CodeWise" "InstallDir"
 checkLegacyUninstall:
 ReadRegStr $1 HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\DongAnCodeWise" "UninstallString"
 StrCmp $1 '$\"$INSTDIR\Uninstall.exe$\"' 0 +2
 DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\DongAnCodeWise"
 WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\DongyaoLingxi" "DisplayName" "东曜·灵犀"
 WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\DongyaoLingxi" "DisplayVersion" "${VERSION}"
 WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\DongyaoLingxi" "UninstallString" '$\"$INSTDIR\Uninstall.exe$\"'
 WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\DongyaoLingxi" "NoModify" 1
 WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\DongyaoLingxi" "NoRepair" 1
 done:
SectionEnd
Section "Uninstall"
 SetShellVarContext current
 ; Only installed application payload is removed; user projects and home configuration are never touched.
 RMDir /r "$INSTDIR\versions"
 Delete "$INSTDIR\active-version.txt"
 Delete "$INSTDIR\Dongyao-Lingxi.exe"
 Delete "$INSTDIR\DongAn-CodeWise.exe"
 Delete "$INSTDIR\Uninstall.exe"
 Delete "$DESKTOP\东曜·灵犀.lnk"
 Delete "$SMPROGRAMS\东曜·灵犀\东曜·灵犀.lnk"
 RMDir "$SMPROGRAMS\东曜·灵犀"
 RMDir "$INSTDIR"
 DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\DongyaoLingxi"
 DeleteRegValue HKCU "Software\DongyaoLingxi" "InstallDir"
SectionEnd
