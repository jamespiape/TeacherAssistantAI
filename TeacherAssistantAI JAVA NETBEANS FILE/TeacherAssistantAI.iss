; Inno Setup 6 script (free: https://jrsoftware.org/isinfo.php)
; Builds installer\TeacherAssistantAI_Setup_<version>.exe from the folder made by build_exe.bat.
; Run build_exe.bat (it passes the version), or open this file in Inno Setup and press Compile.

#ifndef MyAppVersion
  #define MyAppVersion "1.0.0"
#endif
#define MyAppName      "Teacher Assistant AI"
#define MyAppExeName   "TeacherAssistantAI.exe"
#define MyAppPublisher "Teacher Assistant AI"

[Setup]
; Keep this AppId the same in every version so a new Setup upgrades the old one in place.
AppId={{B7C1F5A4-6D2E-4C1B-9E7A-3F5D8A2C9B10}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} {#MyAppVersion}
AppPublisher={#MyAppPublisher}
VersionInfoVersion={#MyAppVersion}
DefaultDirName={autopf}\TeacherAssistantAI
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=yes
OutputDir=installer
OutputBaseFilename=TeacherAssistantAI_Setup_{#MyAppVersion}
SetupIconFile=app.ico
UninstallDisplayName={#MyAppName}
UninstallDisplayIcon={app}\{#MyAppExeName}
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64
ArchitecturesInstallIn64BitMode=x64
; Installs for the current user without administrator rights (the dialog lets the user choose "all users").
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
; Closes the running app during an update, then installs over the old version.
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "Create a &desktop shortcut"; GroupDescription: "Additional shortcuts:"

[Files]
Source: "dist\TeacherAssistantAI\*"; DestDir: "{app}"; Flags: recursesubdirs createallsubdirs ignoreversion

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"
Name: "{group}\Uninstall {#MyAppName}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "Start {#MyAppName}"; Flags: nowait postinstall skipifsilent

; Uninstall removes only the program. The teacher's data (database, lesson plans, uploaded materials)
; stays in C:\Users\<name>\TeacherAssistantAI so nothing is lost when the app is updated or removed.
[Code]
function InitializeUninstall(): Boolean;
begin
  Result := True;
  if not UninstallSilent then
    MsgBox('Your saved lesson plans, syllabi and materials are kept in:' + #13#10 +
           ExpandConstant('{%USERPROFILE}') + '\TeacherAssistantAI' + #13#10#13#10 +
           'They are NOT deleted by the uninstaller.', mbInformation, MB_OK);
end;
