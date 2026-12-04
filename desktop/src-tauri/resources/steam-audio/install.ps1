# Installs Valve's Steam Streaming audio driver and configures its endpoints.
# The Inno Setup installer runs this elevated so both pnputil and the endpoint
# policy changes succeed with a single UAC prompt.
#
# Adapted from MicYou (GPL-3.0), tauri-app/src-tauri/installer.iss.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$x64 = Join-Path $root 'x64'
# The installer is a 32-bit process, so System32 can be redirected to SysWOW64;
# Sysnative always reaches the native 64-bit tools.
$native = Join-Path $env:WINDIR 'Sysnative'
if (-not (Test-Path $native)) { $native = Join-Path $env:WINDIR 'System32' }
$pnputil = Join-Path $native 'pnputil.exe'
$log = Join-Path $env:APPDATA 'Nexus\steam-audio-install.log'
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $log) | Out-Null

function Write-Log([string]$text) {
    $line = '{0} {1}' -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $text
    Add-Content -Path $log -Value $line
}

$reboot = $false
foreach ($inf in @('SteamStreamingSpeakers.inf', 'SteamStreamingMicrophone.inf')) {
    $path = Join-Path $x64 $inf
    if (-not (Test-Path $path)) {
        Write-Log "missing driver package: $path"
        exit 2
    }
    Write-Log "pnputil /add-driver $path /install"
    & $pnputil /add-driver $path /install | Out-String | Add-Content -Path $log
    $code = $LASTEXITCODE
    Write-Log "pnputil exit code: $code"
    if ($code -eq 3010) { $reboot = $true }
    elseif ($code -ne 0) { exit $code }
}

$configure = Join-Path $root 'configure.ps1'
if (Test-Path $configure) {
    # The endpoints are created asynchronously right after pnputil returns, so
    # the first configure attempt can run before they exist.
    $configured = $false
    for ($attempt = 1; $attempt -le 3; $attempt++) {
        Write-Log "configuring Steam Streaming Microphone endpoints (attempt $attempt)"
        & (Join-Path $native 'WindowsPowerShell\v1.0\powershell.exe') `
            -NoProfile -ExecutionPolicy Bypass -File $configure *>&1 |
            Add-Content -Path $log
        if ($LASTEXITCODE -eq 0) {
            $configured = $true
            break
        }
        Write-Log "configure.ps1 exit code: $LASTEXITCODE"
        Start-Sleep -Seconds 3
    }
    if (-not $configured) {
        if ($reboot) {
            Write-Log 'driver staged; reboot required before endpoint configuration'
            exit 3010
        }
        Write-Log 'endpoint configuration failed'
        exit 1
    }
} elseif ($reboot) {
    Write-Log 'driver staged; reboot required before endpoint availability'
    exit 3010
}

Write-Log 'Steam Streaming audio driver installed and configured'
exit 0
