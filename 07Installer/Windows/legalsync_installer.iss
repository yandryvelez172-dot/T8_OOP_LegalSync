; =============================================================================
; LegalSync v2.0 - Script Oficial de Instalador Windows (Inno Setup 6)
; Estudio Juridico Torres Jimenez & Asociados | Equipo CodeLex - ESPE
; Compilacion reproducible: ISCC.exe legalsync_installer.iss -> setup.exe
; =============================================================================

#define MyAppName "LegalSync"
#define MyAppVersion "2.0"
#define MyAppPublisher "Equipo CodeLex - Universidad de las Fuerzas Armadas ESPE"
#define MyAppClient "Estudio Jurídico Torres Jiménez & Asociados"
#define MyDistDir "..\..\06Code\LegalSync\LegalSync\dist"
#define MyConfigExample "..\..\06Code\LegalSync\LegalSync\config\mongo.properties.example"

[Setup]
AppId={{8F3D4B2A-6C91-4E5A-9D17-2B8E4C7A1F20}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} v{#MyAppVersion} — {#MyAppClient}
AppPublisher={#MyAppPublisher}
AppComments=Sistema de Gestión de Expedientes Judiciales, Facturación y Agenda
DefaultDirName={autopf}\{#MyAppName}
DefaultGroupName={#MyAppName}
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
OutputDir=.
OutputBaseFilename=setup
SetupIconFile=legalsync.ico
UninstallDisplayIcon={app}\legalsync.ico
UninstallDisplayName={#MyAppName} v{#MyAppVersion}
Compression=lzma2/ultra64
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
DisableProgramGroupPage=yes

[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Dirs]
Name: "{app}\lib"
Name: "{app}\config"
Name: "{app}\data"
Name: "{app}\reports"

[Files]
; JAR principal compilado con Apache NetBeans Ant (JDK 24)
Source: "{#MyDistDir}\LegalSync.jar"; DestDir: "{app}"; Flags: ignoreversion

; Las 6 librerias requeridas (Gson, MongoDB Sync Driver, BSON, Core, SLF4J)
Source: "{#MyDistDir}\lib\bson-5.2.1.jar"; DestDir: "{app}\lib"; Flags: ignoreversion
Source: "{#MyDistDir}\lib\gson-2.15.0.jar"; DestDir: "{app}\lib"; Flags: ignoreversion
Source: "{#MyDistDir}\lib\mongodb-driver-core-5.2.1.jar"; DestDir: "{app}\lib"; Flags: ignoreversion
Source: "{#MyDistDir}\lib\mongodb-driver-sync-5.2.1.jar"; DestDir: "{app}\lib"; Flags: ignoreversion
Source: "{#MyDistDir}\lib\slf4j-api-2.0.16.jar"; DestDir: "{app}\lib"; Flags: ignoreversion
Source: "{#MyDistDir}\lib\slf4j-nop-2.0.16.jar"; DestDir: "{app}\lib"; Flags: ignoreversion

; Unicamente la plantilla de ejemplo (NUNCA credenciales reales mongo.properties)
Source: "{#MyConfigExample}"; DestDir: "{app}\config"; Flags: ignoreversion

; Lanzadores sin consola negra e icono institucional
Source: "LegalSync.vbs"; DestDir: "{app}"; Flags: ignoreversion
Source: "LegalSync.bat"; DestDir: "{app}"; Flags: ignoreversion
Source: "legalsync.ico"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{sys}\wscript.exe"; Parameters: """{app}\LegalSync.vbs"""; WorkingDir: "{app}"; IconFilename: "{app}\legalsync.ico"; Comment: "Abrir LegalSync — {#MyAppClient}"
Name: "{group}\Desinstalar {#MyAppName}"; Filename: "{uninstallexe}"; IconFilename: "{app}\legalsync.ico"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{sys}\wscript.exe"; Parameters: """{app}\LegalSync.vbs"""; WorkingDir: "{app}"; IconFilename: "{app}\legalsync.ico"; Tasks: desktopicon; Comment: "Abrir LegalSync — {#MyAppClient}"

[Run]
Filename: "{sys}\wscript.exe"; Parameters: """{app}\LegalSync.vbs"""; WorkingDir: "{app}"; Description: "Iniciar {#MyAppName} al finalizar"; Flags: nowait postinstall skipifsilent
