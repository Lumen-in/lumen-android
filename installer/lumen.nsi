Unicode true
!include "MUI2.nsh"
Name "Lumen"
OutFile "../../dist/Lumen-Setup.exe"
InstallDir "$LOCALAPPDATA\Programs\Lumen"
RequestExecutionLevel user
SetCompressor /SOLID lzma
!define MUI_ICON "../assets/icon/icon.ico"
!define MUI_UNICON "../assets/icon/icon.ico"
!define MUI_FINISHPAGE_RUN "$INSTDIR\lumen.exe"
!define UNKEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\Lumen"
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"
Section
  SetOutPath "$INSTDIR"
  File "../../dist/Lumen/*.*"
  WriteUninstaller "$INSTDIR\uninstall.exe"
  CreateShortcut "$SMPROGRAMS\Lumen.lnk" "$INSTDIR\lumen.exe"
  CreateShortcut "$DESKTOP\Lumen.lnk" "$INSTDIR\lumen.exe"
  WriteRegStr HKCU "${UNKEY}" "DisplayName" "Lumen"
  WriteRegStr HKCU "${UNKEY}" "DisplayIcon" "$INSTDIR\lumen.exe"
  WriteRegStr HKCU "${UNKEY}" "UninstallString" '"$INSTDIR\uninstall.exe"'
SectionEnd
Section "Uninstall"
  Delete "$SMPROGRAMS\Lumen.lnk"
  Delete "$DESKTOP\Lumen.lnk"
  Delete "$INSTDIR\lumen.exe"
  Delete "$INSTDIR\*.dll"
  Delete "$INSTDIR\LICENSE.txt"
  Delete "$INSTDIR\NOTICE.txt"
  Delete "$INSTDIR\uninstall.exe"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "${UNKEY}"
SectionEnd
