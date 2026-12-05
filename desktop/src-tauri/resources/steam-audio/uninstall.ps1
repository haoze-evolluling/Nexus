# Removes Valve's Steam Streaming audio driver packages and their device
# instances. The Nexus uninstaller deliberately leaves the driver installed, so
# this script backs the explicit "Uninstall virtual microphone" action in
# Settings. Run elevated; idempotent (exit 0 when nothing is installed).

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
# The installer is a 32-bit process, so System32 can be redirected to SysWOW64;
# Sysnative always reaches the native 64-bit tools.
$native = Join-Path $env:WINDIR 'Sysnative'
if (-not (Test-Path $native)) { $native = Join-Path $env:WINDIR 'System32' }
$pnputil = Join-Path $native 'pnputil.exe'
$sc = Join-Path $native 'sc.exe'
$log = Join-Path $env:APPDATA 'Nexus\steam-audio-uninstall.log'
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $log) | Out-Null

function Write-Log([string]$text) {
    $line = '{0} {1}' -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $text
    Add-Content -Path $log -Value $line
}

$targets = @(
    @{
        Original = 'steamstreamingmicrophone.inf'
        Service = 'SteamStreamingMicrophone'
        SysFile = 'SteamStreamingMicrophone.sys'
    },
    @{
        Original = 'steamstreamingspeakers.inf'
        Service = 'SteamStreamingSpeakers'
        SysFile = 'SteamStreamingSpeakers.sys'
    }
)

# The driver store renames packages to oemXX.inf, so recover the published name
# from the enum-drivers block that mentions the original INF file. Filenames are
# not localized, unlike the field labels around them.
$published = New-Object System.Collections.Generic.List[string]
$enumOutput = & $pnputil /enum-drivers 2>&1 | Out-String
if ($enumOutput) {
    foreach ($block in ($enumOutput -split '\r?\n\r?\n')) {
        $lower = $block.ToLowerInvariant()
        foreach ($target in $targets) {
            if (-not $lower.Contains($target.Original)) { continue }
            foreach ($match in [regex]::Matches($block, '(?i)\boem\d+\.inf\b')) {
                $published.Add($match.Value.ToLowerInvariant())
            }
        }
    }
}
$published = @($published | Sort-Object -Unique)
Write-Log ("driver packages: {0}" -f ($(if ($published.Count) { $published -join ', ' } else { 'none' })))

# Older builds may not expose the package through enum-drivers (for example
# after a partly removed install); DISM reports the same oemXX.inf name.
if ($published.Count -eq 0) {
    try {
        $published = @(Get-WindowsDriver -Online -ErrorAction Stop |
            Where-Object {
                $_.OriginalFileName -match '(?i)steamstreaming(microphone|speakers)\.inf'
            } |
            ForEach-Object { $_.Driver } |
            Sort-Object -Unique)
        if ($published.Count) {
            Write-Log ("driver packages from DISM: {0}" -f ($published -join ', '))
        }
    } catch {
        Write-Log "Get-WindowsDriver fallback failed: $_"
    }
}

$changed = $false
$failed = 0

# Remove the root-enumerated devices first; this also tears down the audio
# endpoints. delete-driver /uninstall is the fallback for devices that are busy.
$devices = @(Get-PnpDevice -ErrorAction SilentlyContinue |
    Where-Object { $_.InstanceId -like 'ROOT\SteamStreaming*' })
foreach ($device in $devices) {
    Write-Log "removing device $($device.InstanceId)"
    try {
        Remove-PnpDevice -InstanceId $device.InstanceId -Confirm:$false -ErrorAction Stop
        $changed = $true
    } catch {
        Write-Log "Remove-PnpDevice failed ($($device.InstanceId)): $_"
        & $pnputil /remove-device $device.InstanceId 2>&1 | Add-Content -Path $log
        $code = $LASTEXITCODE
        Write-Log "pnputil /remove-device exit code: $code"
        if ($code -eq 0 -or $code -eq 3010) {
            $changed = $true
        } else {
            $failed++
        }
    }
}

foreach ($inf in $published) {
    Write-Log "pnputil /delete-driver $inf /uninstall /force"
    & $pnputil /delete-driver $inf /uninstall /force 2>&1 | Add-Content -Path $log
    $code = $LASTEXITCODE
    Write-Log "pnputil /delete-driver $inf exit code: $code"
    if ($code -eq 0 -or $code -eq 3010) {
        $changed = $true
    } else {
        $failed++
    }
}

# delete-driver usually removes the service too; clean up anything it left.
foreach ($target in $targets) {
    if (-not (Get-Service -Name $target.Service -ErrorAction SilentlyContinue)) { continue }
    Write-Log "deleting service $($target.Service)"
    Stop-Service -Name $target.Service -Force -ErrorAction SilentlyContinue
    & $sc delete $target.Service 2>&1 | Add-Content -Path $log
    if ($LASTEXITCODE -eq 0) {
        $changed = $true
    } else {
        Write-Log "sc delete $($target.Service) exit code: $LASTEXITCODE"
    }
}

# The installer copies the .sys files into System32\drivers. Only remove them
# once the matching package is gone, so a failed package deletion cannot leave
# the system with a registered driver whose binary is missing.
$remaining = & $pnputil /enum-drivers 2>&1 | Out-String
$remainingLower = if ($remaining) { $remaining.ToLowerInvariant() } else { '' }
foreach ($target in $targets) {
    if ($remainingLower.Contains($target.Original)) {
        Write-Log "driver package still present: $($target.Original)"
        continue
    }
    $path = Join-Path (Join-Path $native 'drivers') $target.SysFile
    if (-not (Test-Path $path)) { continue }
    try {
        Remove-Item -Path $path -Force -ErrorAction Stop
        Write-Log "removed leftover $path"
        $changed = $true
    } catch {
        Write-Log "could not remove ${path}: $_"
        $failed++
    }
}

# Cycle the endpoint builder so the removed endpoints disappear from apps
# immediately instead of only after the next reboot.
if ($changed) {
    Write-Log 'restarting AudioEndpointBuilder'
    try {
        Restart-Service AudioEndpointBuilder -Force -ErrorAction Stop
    } catch {
        Write-Log "restart AudioEndpointBuilder failed: $_"
    }
    Start-Service Audiosrv -ErrorAction SilentlyContinue
    Start-Sleep -Seconds 2
}

if ($failed -gt 0) {
    Write-Log "finished with $failed failure(s)"
    exit 1
}

Write-Log 'Steam Streaming audio driver removed'
exit 0
