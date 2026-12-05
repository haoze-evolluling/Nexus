; Nexus desktop installer.
;
; Per-user install: no elevation, no WebView2 download at startup, native Inno
; wizard that follows the Windows light/dark setting automatically.
;
; Build with: npm run build:installer
; The build script reads desktop/package.json (the single version source) and
; passes /DAppVersion and /DAppVersion4. The fallbacks below are only used by
; manual ISCC runs.

#ifndef AppVersion
  #define AppVersion "0.0.0"
#endif
#ifndef AppVersion4
  #define AppVersion4 "0.0.0.0"
#endif
#ifndef WizardAppearance
  #define WizardAppearance "dynamic"
#endif

[Setup]
AppId={{6F2C4B9E-3A7D-4E51-9C8B-1D5F0A2E7C34}
AppName=Nexus
AppVersion={#AppVersion}
AppVerName=Nexus {#AppVersion}
AppPublisher=haoze
DefaultDirName={code:GetDefaultDir}
DefaultGroupName=Nexus
DisableProgramGroupPage=yes
DisableDirPage=auto
DisableReadyPage=yes
DisableWelcomePage=no
AllowNoIcons=yes
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=
UsePreviousAppDir=yes
UsePreviousTasks=yes
UsePreviousLanguage=no
OutputDir=..\release
OutputBaseFilename=Nexus_{#AppVersion}_x64-setup
SetupIconFile=..\src-tauri\icons\icon.ico
UninstallDisplayIcon={app}\Nexus.exe
UninstallDisplayName=Nexus
Compression=lzma2/max
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
CloseApplications=yes
CloseApplicationsFilter=Nexus.exe
RestartApplications=no
SetupMutex=NexusSetupMutex
WizardStyle=modern {#WizardAppearance} windows11 includetitlebar
WizardImageFile=assets\wizard-light.png
WizardImageFileDynamicDark=assets\wizard.png
WizardSmallImageFile=..\src-tauri\icons\128x128@2x.png
WizardSmallImageFileDynamicDark=..\src-tauri\icons\128x128@2x.png
ShowLanguageDialog=no
LanguageDetectionMethod=uilanguage
VersionInfoVersion={#AppVersion4}
VersionInfoCompany=haoze
VersionInfoDescription=Nexus Setup
VersionInfoProductName=Nexus
VersionInfoCopyright=Copyright (C) 2026 haoze

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"
Name: "chinesesimplified"; MessagesFile: "compiler:Languages\ChineseSimplified.isl"

[CustomMessages]
english.WelcomeText=Nexus streams the audio playing on this PC to Nexus receivers on your local network.%n%nThis will install Nexus {#AppVersion} for the current user. No administrator rights are required.
chinesesimplified.WelcomeText=Nexus 可将这台电脑正在播放的声音通过局域网推送到 Nexus 接收端。%n%n本次将把 Nexus {#AppVersion} 安装到当前用户，无需管理员权限。
english.LaunchNexus=Launch Nexus
chinesesimplified.LaunchNexus=运行 Nexus
english.WebView2Prompt=The Microsoft Edge WebView2 runtime is not installed. Nexus needs it to run.%n%nSetup will install the runtime now. This requires an internet connection and may take a minute.%n%nContinue?
chinesesimplified.WebView2Prompt=系统中尚未安装 Microsoft Edge WebView2 运行时，Nexus 需要它才能运行。%n%n安装程序现在会安装该运行时。此步骤需要联网，可能需要一分钟。%n%n是否继续？
english.WebView2Failed=The WebView2 runtime could not be installed. Install it from https://go.microsoft.com/fwlink/p/?LinkId=2124703 and run Setup again.
chinesesimplified.WebView2Failed=无法安装 WebView2 运行时。请先从 https://go.microsoft.com/fwlink/p/?LinkId=2124703 安装，然后重新运行安装程序。
english.WebView2Cancelled=Setup was cancelled because the WebView2 runtime is required.
chinesesimplified.WebView2Cancelled=由于 Nexus 需要 WebView2 运行时，安装已取消。

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "..\src-tauri\target\release\nexus-desktop.exe"; DestDir: "{app}"; DestName: "Nexus.exe"; Flags: ignoreversion
; Virtual-microphone driver package and endpoint configuration.
Source: "..\src-tauri\resources\steam-audio\*"; DestDir: "{app}\resources\steam-audio"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "..\src-tauri\resources\LICENSE-SteamAudio.txt"; DestDir: "{app}\resources"; Flags: ignoreversion
; Stored compressed in Setup and extracted only when the runtime is missing.
Source: "..\.tools\MicrosoftEdgeWebview2Setup.exe"; DestDir: "{tmp}"; Flags: dontcopy

[InstallDelete]
; Remove the uninstaller left by the previous NSIS-based installer so a single
; entry remains in Settings > Apps.
Type: files; Name: "{app}\uninstall.exe"; Check: HasLegacyNsis
Type: files; Name: "{userprograms}\Nexus\Nexus.lnk"; Check: HasLegacyNsis
Type: dirifempty; Name: "{userprograms}\Nexus"; Check: HasLegacyNsis

[Icons]
Name: "{autoprograms}\Nexus"; Filename: "{app}\Nexus.exe"; WorkingDir: "{app}"; Comment: "Nexus"
Name: "{autodesktop}\Nexus"; Filename: "{app}\Nexus.exe"; WorkingDir: "{app}"; Comment: "Nexus"; Tasks: desktopicon

[Run]
Filename: "{app}\Nexus.exe"; Description: "{cm:LaunchNexus}"; WorkingDir: "{app}"; Flags: nowait postinstall skipifsilent

[Code]
const
  WebView2ClientKey = 'SOFTWARE\Microsoft\EdgeUpdate\Clients\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}';
  LegacyUninstallKey = 'Software\Microsoft\Windows\CurrentVersion\Uninstall\Nexus';
  LegacyInstallKey = 'Software\haoze\Nexus';

function HasLegacyNsis: Boolean;
begin
  Result := RegKeyExists(HKCU, LegacyUninstallKey);
end;

function GetDefaultDir(Param: String): String;
var
  Dir: String;
begin
  { A previous NSIS install may live outside the default folder. }
  if RegQueryStringValue(HKCU, LegacyInstallKey, '', Dir) and
     (Dir <> '') and DirExists(Dir) then
    Result := Dir
  else
    Result := ExpandConstant('{localappdata}\Nexus');
end;

function GetWebView2Version: String;
var
  Version: String;
begin
  Version := '';
  if RegQueryStringValue(HKLM64, WebView2ClientKey, 'pv', Version) then
    Result := Version
  else if RegQueryStringValue(HKLM32, WebView2ClientKey, 'pv', Version) then
    Result := Version
  else if RegQueryStringValue(HKCU, WebView2ClientKey, 'pv', Version) then
    Result := Version
  else
    Result := '';
end;

procedure CloseRunningApp;
var
  ResultCode: Integer;
begin
  { Ask the running app to close, then force it if it is still there. The app
    keeps no unsaved state, and leaving it running makes the file copy or the
    uninstall fail with a locked Nexus.exe. taskkill returns 128 when no
    matching process exists, which keeps normal installs fast. }
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/IM Nexus.exe /T', '',
    SW_HIDE, ewWaitUntilTerminated, ResultCode);
  if ResultCode = 128 then
    exit;

  Log('Closing the running Nexus process');
  Sleep(800);
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/IM Nexus.exe /F /T', '',
    SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Sleep(300);
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  ResultCode: Integer;
begin
  Result := '';
  if GetWebView2Version() = '' then
  begin
    if not WizardSilent() then
    begin
      if SuppressibleMsgBox(ExpandConstant('{cm:WebView2Prompt}'),
           mbConfirmation, MB_OKCANCEL, IDOK) = IDCANCEL then
      begin
        Result := ExpandConstant('{cm:WebView2Cancelled}');
        exit;
      end;
    end;

    ExtractTemporaryFile('MicrosoftEdgeWebview2Setup.exe');
    if (not Exec(ExpandConstant('{tmp}\MicrosoftEdgeWebview2Setup.exe'),
         '/install', '', SW_SHOW, ewWaitUntilTerminated, ResultCode)) or
       ((ResultCode <> 0) and (ResultCode <> 3010)) or
       (GetWebView2Version() = '') then
    begin
      Result := ExpandConstant('{cm:WebView2Failed}');
      exit;
    end;

    Log('WebView2 runtime installed');
  end;

  CloseRunningApp;
end;

procedure CleanupLegacyInstall;
begin
  if RegKeyExists(HKCU, LegacyUninstallKey) then
  begin
    RegDeleteKeyIncludingSubkeys(HKCU, LegacyUninstallKey);
    Log('Removed legacy NSIS uninstall entry');
  end;

  if RegKeyExists(HKCU, LegacyInstallKey) then
  begin
    RegDeleteKeyIncludingSubkeys(HKCU, LegacyInstallKey);
    Log('Removed legacy NSIS install key');
  end;

  RegDeleteKeyIfEmpty(HKCU, 'Software\haoze');
end;

function PowerShellPath: String;
begin
  { The 32-bit installer must use the native PowerShell to reach 64-bit
    pnputil; Sysnative is absent on 32-bit Windows. }
  Result := ExpandConstant('{sysnative}\WindowsPowerShell\v1.0\powershell.exe');
  if not FileExists(Result) then
    Result := ExpandConstant('{sys}\WindowsPowerShell\v1.0\powershell.exe');
end;

{ Installs Valve's Steam Streaming audio driver and configures its endpoints.
  The app installer stays per-user; only this helper is elevated, so the user
  sees one UAC prompt and can still decline without aborting Nexus. }
procedure InstallSteamAudioDriver;
var
  Script: String;
  ResultCode: Integer;
  Started: Boolean;
begin
  Script := ExpandConstant('{app}\resources\steam-audio\install.ps1');
  if not FileExists(Script) then
  begin
    Log('Steam audio install script missing; skipping virtual microphone');
    exit;
  end;

  Started := ShellExec('runas', PowerShellPath,
    '-NoProfile -ExecutionPolicy Bypass -File "' + Script + '"',
    ExpandConstant('{app}'), SW_HIDE, ewWaitUntilTerminated, ResultCode);
  if not Started then
    Log('Steam audio driver install was cancelled or could not start')
  else if ResultCode = 3010 then
    Log('Steam audio driver staged; a reboot is required to finish setup')
  else if ResultCode <> 0 then
    Log('Steam audio driver install failed with code ' + IntToStr(ResultCode))
  else
    Log('Steam audio driver installed and configured');
end;

procedure CurStepChanged(CurStep: TSetupStep);
begin
  if CurStep = ssPostInstall then
  begin
    CleanupLegacyInstall;
    InstallSteamAudioDriver;
  end;
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
begin
  if CurUninstallStep = usUninstall then
    CloseRunningApp;
end;

procedure InitializeWizard;
var
  Gap: Integer;
begin
  WizardForm.WelcomeLabel2.Caption := ExpandConstant('{cm:WelcomeText}');
  { Use the existing Next/Cancel gap for the Back/Next pair too. }
  Gap := WizardForm.CancelButton.Left - WizardForm.NextButton.Left -
    WizardForm.NextButton.Width;
  WizardForm.BackButton.Left :=
    WizardForm.NextButton.Left - WizardForm.BackButton.Width - Gap;
end;
