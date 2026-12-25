#define AppName "SoundBeats C30"
#define AppVersion "0.6.8 Beta"
#define AppVersionFile "0.6.8-Beta"

[Setup]
AppId={{1C37E1A9-3992-4B0C-9F81-91D06F603B4C}
AppName={#AppName}
AppVersion={#AppVersion}
AppPublisher=SoundBeats
DefaultDirName={localappdata}\Programs\SoundBeats C30
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputDir=build\installer
OutputBaseFilename=SoundBeats-C30-{#AppVersionFile}-Setup
SetupIconFile=assets\app.ico
UninstallDisplayIcon={app}\SoundBeatsC30.exe
Compression=lzma2
SolidCompression=yes
CloseApplications=no

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; Flags: unchecked

[Files]
Source: "build\SoundBeatsC30.exe"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\{#AppName}"; Filename: "{app}\SoundBeatsC30.exe"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\SoundBeatsC30.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\SoundBeatsC30.exe"; Description: "Launch {#AppName}"; Flags: nowait postinstall skipifsilent

[Code]
function FindSoundBeatsWindow(ClassName: String; WindowName: LongWord): HWND;
  external 'FindWindowW@user32.dll stdcall';
function PostSoundBeatsMessage(Window: HWND; Msg, WParam: LongWord; LParam: LongInt): Boolean;
  external 'PostMessageW@user32.dll stdcall';

function StopSoundBeats(): Boolean;
var
  Window: HWND;
  Count: Integer;
begin
  Window := FindSoundBeatsWindow('PeatsC30MainWindow', 0);
  if Window <> 0 then begin
    PostSoundBeatsMessage(Window, $8004, 0, 0);
    for Count := 1 to 50 do begin
      Sleep(100);
      Window := FindSoundBeatsWindow('PeatsC30MainWindow', 0);
      if Window = 0 then Break;
    end;
  end;
  Result := Window = 0;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  Result := '';
  if not StopSoundBeats() then
    Result := 'Exit SoundBeats C30 from the system tray, then try again.';
end;

function InitializeUninstall(): Boolean;
begin
  Result := StopSoundBeats();
  if not Result then
    MsgBox('Exit SoundBeats C30 from the system tray before uninstalling.', mbInformation, MB_OK);
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  Command, Expected: String;
begin
  if CurUninstallStep = usUninstall then begin
    Expected := '"' + ExpandConstant('{app}\SoundBeatsC30.exe') + '" --tray';
    if RegQueryStringValue(HKCU, 'Software\Microsoft\Windows\CurrentVersion\Run', 'PeatsC30', Command) then
      if CompareText(Command, Expected) = 0 then
        RegDeleteValue(HKCU, 'Software\Microsoft\Windows\CurrentVersion\Run', 'PeatsC30');
  end;
end;
