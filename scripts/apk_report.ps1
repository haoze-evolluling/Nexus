# APK 原生库报告：列出包内包含 native .so 的 ABI 及 .so 数量。
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File scripts\apk_report.ps1 <apk-path>
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$ApkPath
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

try {
    $resolved = (Resolve-Path -LiteralPath $ApkPath).Path
    $zip = [System.IO.Compression.ZipFile]::OpenRead($resolved)
    try {
        $soEntries = @($zip.Entries | Where-Object { $_.FullName -match '^lib/[^/]+/.+\.so$' })
        $abis = @($soEntries | ForEach-Object { ($_.FullName -split '/')[1] } | Sort-Object -Unique)
        $abiText = if ($abis.Count -gt 0) { $abis -join ', ' } else { 'none' }
        Write-Output ("Native lib ABIs : {0}" -f $abiText)
        Write-Output ("Native .so count: {0}" -f $soEntries.Count)
    }
    finally {
        $zip.Dispose()
    }
}
catch {
    Write-Output ("[WARN] Unable to inspect APK: {0}" -f $_.Exception.Message)
    exit 1
}
