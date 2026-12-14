[Setup]
AppId=ChepeBeat.sv.local
AppName=ChepeBeat
AppVersion=0.1.0
DefaultDirName={localappdata}\Programs\ChepeBeat
DefaultGroupName=ChepeBeat
PrivilegesRequired=lowest
OutputDir=..\SALIDA
OutputBaseFilename=ChepeBeat-Windows-Setup
Compression=lzma2
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
UninstallDisplayIcon={app}\chepebeat.exe
SetupIconFile=..\platform\app_icon.ico
[Files]
Source: "..\SALIDA\ChepeBeat-Windows\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
[Icons]
Name: "{group}\ChepeBeat"; Filename: "{app}\chepebeat.exe"
Name: "{autodesktop}\ChepeBeat"; Filename: "{app}\chepebeat.exe"; Tasks: desktopicon
[Tasks]
Name: desktopicon; Description: "Crear acceso directo en el escritorio"; Flags: unchecked
[Run]
Filename: "{app}\chepebeat.exe"; Description: "Abrir ChepeBeat"; Flags: nowait postinstall skipifsilent
